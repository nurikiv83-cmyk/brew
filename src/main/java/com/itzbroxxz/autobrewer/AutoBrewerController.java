package com.itzbroxxz.autobrewer;

import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.Potion;
import net.minecraft.potion.Potions;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.BrewingStandScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

public class AutoBrewerController {
	private static final int[] BOTTLE_SLOTS = {0, 1, 2};
	private static final int INGREDIENT_SLOT = 3;
	private static final int FUEL_SLOT = 4;
	private static final int PLAYER_INV_START = 5;
	private static final int PLAYER_INV_END = 41; // exclusive (slots 5..40)

	// Har bir bosish orasidagi kutish (6 tick = ~0.3 sekund) — anti-cheat va server xavfsizligi uchun
	private static final int ACTION_COOLDOWN_TICKS = 6;
	// Ekran yopiq bo'lsa, qayta ochib tekshirish oralig'i (40 tick = ~2 sekund)
	private static final int REOPEN_COOLDOWN_TICKS = 40;
	private static final double MAX_REACH_SQ = 4.5 * 4.5;

	// Faqat shu Minecraft oynasiga (akkauntga) tegishli mustaqil holat
	private boolean enabled = false;
	private int cooldown = 0;
	private BlockPos targetStandPos = null;
	private boolean notifiedScreenClosed = false;

	public boolean isEnabled() {
		return enabled;
	}

	public void setTargetStandPos(BlockPos pos) {
		this.targetStandPos = pos;
	}

	public void toggle(MinecraftClient client) {
		if (enabled) {
			stop(client, "§c[AutoBrewer | " + getAccountName(client) + "] To'xtatildi.");
		} else {
			enabled = true;
			cooldown = 2;
			notifiedScreenClosed = false;
			sendMessage(client, "§a[AutoBrewer | " + getAccountName(client) + "] Ishga tushdi! Water -> Awkward -> Strength (8:00)");
		}
	}

	public void stop(MinecraftClient client, String reason) {
		enabled = false;
		cooldown = 0;
		notifiedScreenClosed = false;
		if (reason != null && !reason.isEmpty()) {
			sendMessage(client, reason);
		}
	}

	public void onScreenClosed(MinecraftClient client) {
		if (!notifiedScreenClosed) {
			notifiedScreenClosed = true;
			sendMessage(client, "§e[AutoBrewer | " + getAccountName(client) + "] Ekran yopildi — yaqinda tursangiz fonda davom etadi.");
		}
	}

	public void tick(MinecraftClient client) {
		if (!enabled) {
			return;
		}

		ClientPlayerEntity player = client.player;
		ClientPlayerInteractionManager interaction = client.interactionManager;
		if (player == null || interaction == null || client.world == null) {
			stop(client, null);
			return;
		}

		if (cooldown > 0) {
			cooldown--;
			return;
		}

		// Agar Brewing Stand ekrani yopiq bo'lsa, saqlangan Brewing Standni avtomatik qayta ochamiz
		if (!(player.currentScreenHandler instanceof BrewingStandScreenHandler handler)) {
			if (targetStandPos != null
					&& client.world.getBlockState(targetStandPos).isOf(Blocks.BREWING_STAND)
					&& player.squaredDistanceTo(Vec3d.ofCenter(targetStandPos)) <= MAX_REACH_SQ) {
				BlockHitResult hitResult = new BlockHitResult(
						Vec3d.ofCenter(targetStandPos),
						Direction.UP,
						targetStandPos,
						false
				);
				interaction.interactBlock(player, Hand.MAIN_HAND, hitResult);
				cooldown = REOPEN_COOLDOWN_TICKS;
			} else {
				// Agar uzoqlashib ketgan bo'lsa, qaytib yaqinlashguncha kutadi
				cooldown = REOPEN_COOLDOWN_TICKS;
			}
			return;
		}

		notifiedScreenClosed = false;
		int syncId = handler.syncId;
		String acc = getAccountName(client);

		// Agar kursorda biror item qolib ketgan bo'lsa, uni bo'sh slotga qaytaramiz
		if (!handler.getCursorStack().isEmpty()) {
			int emptyInvSlot = findEmptyInventorySlot(handler);
			if (emptyInvSlot != -1) {
				clickSlot(interaction, syncId, emptyInvSlot, 0, SlotActionType.PICKUP, player);
				cooldown = ACTION_COOLDOWN_TICKS;
				return;
			}
			stop(client, "§c[AutoBrewer | " + acc + "] Inventory to'lib qoldi!");
			return;
		}

		// 1) Hozir pishayotgan bo'lsa kutamiz
		if (handler.getBrewTime() > 0) {
			cooldown = 5;
			return;
		}

		// 2) Fuel (Blaze Powder) kam bo'lsa to'ldiramiz
		ItemStack fuelStack = handler.getSlot(FUEL_SLOT).getStack();
		if (handler.getFuel() <= 1 && fuelStack.isEmpty()) {
			int blazeSlot = findItemInInventory(handler, Items.BLAZE_POWDER);
			if (blazeSlot == -1) {
				stop(client, "§c[AutoBrewer | " + acc + "] Yoqilg'i uchun Blaze Powder tugadi!");
				return;
			}
			moveOneItem(interaction, syncId, blazeSlot, FUEL_SLOT, player);
			cooldown = ACTION_COOLDOWN_TICKS;
			return;
		}

		// 3) Tayyor Strength (8:00) potionlarni inventoryga chiqaramiz
		for (int slot : BOTTLE_SLOTS) {
			ItemStack stack = handler.getSlot(slot).getStack();
			if (isPotion(stack, Potions.LONG_STRENGTH)) {
				if (findEmptyInventorySlot(handler) == -1) {
					stop(client, "§c[AutoBrewer | " + acc + "] Tayyor potionlarni qo'yishga joy yo'q (inventory to'la)!");
					return;
				}
				clickSlot(interaction, syncId, slot, 0, SlotActionType.QUICK_MOVE, player);
				cooldown = ACTION_COOLDOWN_TICKS;
				return;
			}
		}

		// 4) Shisha slotlarini tahlil qilamiz
		int emptyCount = 0;
		int waterCount = 0;
		int awkwardCount = 0;
		int strengthCount = 0;
		int otherCount = 0;
		int firstEmptySlot = -1;

		for (int slot : BOTTLE_SLOTS) {
			ItemStack stack = handler.getSlot(slot).getStack();
			if (stack.isEmpty()) {
				emptyCount++;
				if (firstEmptySlot == -1) {
					firstEmptySlot = slot;
				}
			} else if (isPotion(stack, Potions.WATER)) {
				waterCount++;
			} else if (isPotion(stack, Potions.AWKWARD)) {
				awkwardCount++;
			} else if (isPotion(stack, Potions.STRENGTH)) {
				strengthCount++;
			} else {
				otherCount++;
			}
		}

		if (otherCount > 0) {
			stop(client, "§e[AutoBrewer | " + acc + "] Brewing Stand ichida begona potion bor! Olib tashlab qayta yoqing.");
			return;
		}

		// 5) Bo'sh slot bo'lsa Water Bottle solamiz
		if (firstEmptySlot != -1 && awkwardCount == 0 && strengthCount == 0) {
			int waterSlot = findWaterBottleInInventory(handler);
			if (waterSlot != -1) {
				moveFullStack(interaction, syncId, waterSlot, firstEmptySlot, player);
				cooldown = ACTION_COOLDOWN_TICKS;
				return;
			} else if (emptyCount == 3) {
				stop(client, "§a[AutoBrewer | " + acc + "] Tayyor! Inventorydagi barcha Water Bottlelar pishirildi.");
				return;
			}
		}

		// 6) Bosqichga qarab kerakli ingredientni qo'yamiz
		Item neededIngredient = null;
		String ingredientName = "";
		if (strengthCount > 0) {
			neededIngredient = Items.REDSTONE;
			ingredientName = "Redstone Dust";
		} else if (awkwardCount > 0) {
			neededIngredient = Items.BLAZE_POWDER;
			ingredientName = "Blaze Powder";
		} else if (waterCount > 0) {
			neededIngredient = Items.NETHER_WART;
			ingredientName = "Nether Wart";
		}

		if (neededIngredient == null) {
			cooldown = 5;
			return;
		}

		ItemStack currentIngredient = handler.getSlot(INGREDIENT_SLOT).getStack();
		if (currentIngredient.isOf(neededIngredient)) {
			cooldown = 8;
			return;
		}

		if (!currentIngredient.isEmpty()) {
			if (findEmptyInventorySlot(handler) == -1) {
				stop(client, "§c[AutoBrewer | " + acc + "] Ingredientni chiqarishga inventoryda joy yo'q!");
				return;
			}
			clickSlot(interaction, syncId, INGREDIENT_SLOT, 0, SlotActionType.QUICK_MOVE, player);
			cooldown = ACTION_COOLDOWN_TICKS;
			return;
		}

		int ingSlot = findItemInInventory(handler, neededIngredient);
		if (ingSlot == -1) {
			stop(client, "§c[AutoBrewer | " + acc + "] Inventoryda " + ingredientName + " tugadi!");
			return;
		}

		moveOneItem(interaction, syncId, ingSlot, INGREDIENT_SLOT, player);
		cooldown = ACTION_COOLDOWN_TICKS;
	}

	private static String getAccountName(MinecraftClient client) {
		if (client.getSession() != null && client.getSession().getUsername() != null) {
			return client.getSession().getUsername();
		}
		return "Account";
	}

	private static boolean isPotion(ItemStack stack, RegistryEntry<Potion> target) {
		if (!stack.isOf(Items.POTION)) {
			return false;
		}
		PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
		return contents != null && contents.matches(target);
	}

	private static int findWaterBottleInInventory(BrewingStandScreenHandler handler) {
		for (int i = PLAYER_INV_START; i < PLAYER_INV_END; i++) {
			if (isPotion(handler.getSlot(i).getStack(), Potions.WATER)) {
				return i;
			}
		}
		return -1;
	}

	private static int findItemInInventory(BrewingStandScreenHandler handler, Item item) {
		for (int i = PLAYER_INV_START; i < PLAYER_INV_END; i++) {
			if (handler.getSlot(i).getStack().isOf(item)) {
				return i;
			}
		}
		return -1;
	}

	private static int findEmptyInventorySlot(BrewingStandScreenHandler handler) {
		for (int i = PLAYER_INV_START; i < PLAYER_INV_END; i++) {
			if (handler.getSlot(i).getStack().isEmpty()) {
				return i;
			}
		}
		return -1;
	}

	private static void moveFullStack(ClientPlayerInteractionManager interaction, int syncId,
	                                  int fromSlot, int toSlot, ClientPlayerEntity player) {
		clickSlot(interaction, syncId, fromSlot, 0, SlotActionType.PICKUP, player);
		clickSlot(interaction, syncId, toSlot, 0, SlotActionType.PICKUP, player);
	}

	private static void moveOneItem(ClientPlayerInteractionManager interaction, int syncId,
	                                int fromSlot, int toSlot, ClientPlayerEntity player) {
		clickSlot(interaction, syncId, fromSlot, 0, SlotActionType.PICKUP, player);
		clickSlot(interaction, syncId, toSlot, 1, SlotActionType.PICKUP, player);
		clickSlot(interaction, syncId, fromSlot, 0, SlotActionType.PICKUP, player);
	}

	private static void clickSlot(ClientPlayerInteractionManager interaction, int syncId,
	                              int slotId, int button, SlotActionType actionType,
	                              ClientPlayerEntity player) {
		interaction.clickSlot(syncId, slotId, button, actionType, player);
	}

	private static void sendMessage(MinecraftClient client, String text) {
		if (client.player != null) {
			client.player.sendMessage(Text.literal(text), false);
		}
	}
}

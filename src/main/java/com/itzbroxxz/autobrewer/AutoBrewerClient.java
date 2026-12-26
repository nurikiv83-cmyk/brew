package com.itzbroxxz.autobrewer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.screen.ingame.BrewingStandScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;

public class AutoBrewerClient implements ClientModInitializer {
	public static final AutoBrewerController CONTROLLER = new AutoBrewerController();

	@Override
	public void onInitializeClient() {
		// Qaysi Brewing Standni ochganimizni eslab qolish (ekran yopilsa ham qaytib ochib ishlashi uchun)
		UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
			if (world.isClient() && world.getBlockState(hitResult.getBlockPos()).isOf(Blocks.BREWING_STAND)) {
				CONTROLLER.setTargetStandPos(hitResult.getBlockPos());
			}
			return ActionResult.PASS;
		});

		ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
			if (screen instanceof BrewingStandScreen) {
				int x = (scaledWidth / 2) + 92;
				int y = (scaledHeight / 2) - 70;

				ButtonWidget toggleButton = ButtonWidget.builder(getButtonLabel(), btn -> {
					CONTROLLER.toggle(client);
					btn.setMessage(getButtonLabel());
				}).dimensions(x, y, 88, 20).build();

				Screens.getButtons(screen).add(toggleButton);

				// Ekran yopilganda TO'XTATMAYMIZ — fonda davom etishi uchun
				ScreenEvents.remove(screen).register(removed -> {
					if (CONTROLLER.isEnabled()) {
						CONTROLLER.onScreenClosed(client);
					}
				});

				ScreenEvents.afterTick(screen).register(ticked -> {
					toggleButton.setMessage(getButtonLabel());
				});
			}
		});

		ClientTickEvents.END_CLIENT_TICK.register(CONTROLLER::tick);
	}

	private static Text getButtonLabel() {
		return CONTROLLER.isEnabled()
				? Text.literal("§aAutoBrew: ON")
				: Text.literal("§cAutoBrew: OFF");
	}
}

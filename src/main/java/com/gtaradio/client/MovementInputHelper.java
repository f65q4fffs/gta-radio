package com.gtaradio.client;

import com.gtaradio.client.ui.GtaViRadioScreen;
import com.gtaradio.client.ui.RadioWheelScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;

/**
 * Keeps full player movement (walk, sprint, jump, sneak, steering) AND right-click
 * in-game item/block/entity usage working seamlessly while a radio wheel/carousel is open.
 */
public final class MovementInputHelper {
    private static boolean rightClickHeld = false;
    private static int rightClickDelay = 0;

    private MovementInputHelper() {
    }

    public static boolean isRadioOverlayOpen(Minecraft mc) {
        return mc.screen instanceof RadioWheelScreen || mc.screen instanceof GtaViRadioScreen;
    }

    /**
     * Writes directly into Player's Input from physical GLFW state, bypassing
     * KeyMapping.isConflictContextAndModifierActive() which returns false when any Screen is open.
     */
    public static void onMovementInputUpdate(MovementInputUpdateEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options == null || !isRadioOverlayOpen(mc)) {
            return;
        }
        Input input = event.getInput();
        input.up = KeyBindings.isPhysicallyDown(mc.options.keyUp);
        input.down = KeyBindings.isPhysicallyDown(mc.options.keyDown);
        input.left = KeyBindings.isPhysicallyDown(mc.options.keyLeft);
        input.right = KeyBindings.isPhysicallyDown(mc.options.keyRight);
        input.jumping = KeyBindings.isPhysicallyDown(mc.options.keyJump);
        input.shiftKeyDown = KeyBindings.isPhysicallyDown(mc.options.keyShift);

        input.forwardImpulse = (input.up == input.down) ? 0.0f : (input.up ? 1.0f : -1.0f);
        input.leftImpulse = (input.left == input.right) ? 0.0f : (input.left ? 1.0f : -1.0f);

        if (input.shiftKeyDown) {
            float sneakMul = 0.3f;
            if (mc.player.getAttribute(Attributes.SNEAKING_SPEED) != null) {
                sneakMul = (float) Math.max(0.0, Math.min(1.0, mc.player.getAttributeValue(Attributes.SNEAKING_SPEED)));
            }
            input.forwardImpulse *= sneakMul;
            input.leftImpulse *= sneakMul;
        }

        boolean sprintDown = KeyBindings.isPhysicallyDown(mc.options.keySprint);
        if (sprintDown && input.forwardImpulse > 0.0f && !input.shiftKeyDown && !mc.player.isUsingItem()) {
            mc.player.setSprinting(true);
        }
    }

    public static void onWheelRightClickPressed() {
        rightClickHeld = true;
        triggerUseItemOnce();
    }

    public static void onWheelRightClickReleased() {
        rightClickHeld = false;
        releaseUseItem();
    }

    public static void onWheelClosed() {
        releaseUseItem();
        rightClickHeld = false;
        rightClickDelay = 0;
    }

    public static void tickRightClickWhileWheelOpen() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options == null || !isRadioOverlayOpen(mc)) {
            return;
        }
        if (rightClickDelay > 0) {
            rightClickDelay--;
        }
        boolean physicallyHeld = KeyBindings.isPhysicallyDown(mc.options.keyUse);
        if (physicallyHeld) {
            rightClickHeld = true;
            if (rightClickDelay == 0 && !mc.player.isUsingItem()) {
                triggerUseItemOnce();
            }
        } else if (rightClickHeld) {
            rightClickHeld = false;
            releaseUseItem();
        }
    }

    private static void triggerUseItemOnce() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gameMode == null || mc.level == null) {
            return;
        }
        if (mc.gameMode.isDestroying() || mc.player.isHandsBusy()) {
            return;
        }
        rightClickDelay = 4;

        HitResult hit = mc.hitResult;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = mc.player.getItemInHand(hand);

            if (hit != null && hit.getType() == HitResult.Type.ENTITY && hit instanceof EntityHitResult ehr) {
                InteractionResult r = mc.gameMode.interactAt(mc.player, ehr.getEntity(), ehr, hand);
                if (!r.consumesAction()) {
                    r = mc.gameMode.interact(mc.player, ehr.getEntity(), hand);
                }
                if (r.consumesAction()) {
                    if (r.shouldSwing()) {
                        mc.player.swing(hand);
                    }
                    return;
                }
            } else if (hit != null && hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult bhr) {
                InteractionResult r = mc.gameMode.useItemOn(mc.player, hand, bhr);
                if (r.consumesAction()) {
                    if (r.shouldSwing()) {
                        mc.player.swing(hand);
                    }
                    return;
                }
                if (r == InteractionResult.FAIL) {
                    return;
                }
            }

            if (!stack.isEmpty()) {
                InteractionResult r = mc.gameMode.useItem(mc.player, hand);
                if (r.consumesAction()) {
                    if (r.shouldSwing()) {
                        mc.player.swing(hand);
                    }
                    return;
                }
            }
        }
    }

    private static void releaseUseItem() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.gameMode != null && mc.player.isUsingItem()) {
            mc.gameMode.releaseUsingItem(mc.player);
        }
    }
}

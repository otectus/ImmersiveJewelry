package com.otectus.immersivejewelry.smoketest;

import com.otectus.immersivejewelry.client.presentation.worn.WornAppearance;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import com.otectus.immersivejewelry.equipment.JewelryEquipment;
import com.otectus.immersivejewelry.equipment.builtin.BuiltinSlots;
import com.otectus.immersivejewelry.equipment.builtin.SlotType;
import com.mojang.authlib.GameProfile;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

/** Opt-in, disposable client world. Exercise the registered player layers after real equipment sync. */
final class WornLayerChecks {
    private static final String[] FORMS = {"ring", "ring", "amulet", "bracelet", "circlet"};
    private static final String[] STONES = {"ruby", "diamond", "emerald", "amethyst", "sapphire"};
    private static final UUID REMOTE = UUID.fromString("938ac003-1cee-43d4-b106-a9fbabdc6977");
    private final CameraType camera;
    private final int fov;
    private final boolean hideGui;

    WornLayerChecks(Minecraft mc) {
        camera = mc.options.getCameraType();
        fov = mc.options.fov().get();
        hideGui = mc.options.hideGui;
    }

    private static ItemStack piece(JewelryDefinitions defs, int index) {
        return ClientSmokeTest.piece(defs, FORMS[index], STONES[index], "round", ClientSmokeTest.GOLD, "polished", .9F);
    }

    private static void equip(Minecraft mc, int mask) {
        ClientSmokeTest.server(mc, (server, player) -> setEquipment(player, mask));
    }

    private static void setEquipment(Player player, int mask) {
        for (int i = 0; i < SlotType.TOTAL; i++) {
            ItemStack stack = (mask & (1 << i)) != 0 ? piece(JewelryDefinitions.server(), i) : ItemStack.EMPTY;
            if (JewelryEquipment.curiosActive()) CuriosSlots.set(player, i, stack);
            else BuiltinSlots.get(player).orElseThrow(IllegalStateException::new).setStackInSlot(i, stack);
        }
    }

    private static int mask(Player player) {
        if (player == null) return -1;
        int observed = 0;
        var slots = WornAppearance.of(player.getId());
        for (int i = 0; i < SlotType.TOTAL; i++) {
            boolean occupied = JewelryEquipment.curiosActive() ? CuriosSlots.occupied(player, i)
                    : i < slots.size() && !slots.get(i).isEmpty();
            if (occupied) observed |= 1 << i;
        }
        return observed;
    }

    private static void capture(Minecraft mc, String view, int expected) {
        ClientSmokeTest.checks.put("layer_sync_" + view, mask(mc.player) == expected);
        ClientSmokeTest.shot(mc, "smoketest_layer_" + view);
    }

    // Send the normal player-info announcement. Equipment is installed before entity tracking begins,
    // so only the actual tracking and slot sync handlers can populate the viewer's remote player.
    private static void observe(Minecraft mc) {
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        ClientSmokeTest.server(mc, (server, viewer) -> {
            var level = server.overworld();
            var wearer = new FakePlayer(level, new GameProfile(REMOTE, "Goldsmith"));
            wearer.moveTo(viewer.getX(), viewer.getY(), viewer.getZ() - 4, 0, 0);
            wearer.setYHeadRot(0);
            setEquipment(wearer, 31);
            viewer.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(wearer)));
            level.addNewPlayer(wearer);
        });
    }

    private static void removeWearer(Minecraft mc) {
        ClientSmokeTest.server(mc, (server, viewer) -> {
            var level = server.overworld();
            if (level.getPlayerByUUID(REMOTE) instanceof FakePlayer wearer)
                level.removePlayerImmediately(wearer, Entity.RemovalReason.DISCARDED);
            viewer.connection.send(new ClientboundPlayerInfoRemovePacket(List.of(REMOTE)));
        });
    }

    boolean tick(Minecraft mc, int tick) {
        switch (tick) {
            case 0 -> {
                ClientSmokeTest.stand(mc, ClientSmokeTest.wheel().offset(-3, 0, 0), 3, 0);
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                mc.options.hideGui = true;
                mc.options.fov().set(52);
                equip(mc, 0);
            }
            case 18 -> capture(mc, "empty", 0);
            case 20 -> equip(mc, 1);
            case 36 -> capture(mc, "right", 1);
            case 38 -> equip(mc, 2);
            case 54 -> capture(mc, "left", 2);
            case 56 -> equip(mc, 3);
            case 72 -> capture(mc, "both", 3);
            case 74 -> equip(mc, 31);
            case 90 -> capture(mc, "front", 31);
            case 92 -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            case 104 -> capture(mc, "rear", 31);
            case 106 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                equip(mc, 2);
            }
            case 121 -> { if (JewelryEquipment.curiosActive()) CuriosSlots.display(mc.player, false, ItemStack.EMPTY); }
            case 130 -> { if (JewelryEquipment.curiosActive()) capture(mc, "hidden", 2); }
            case 132 -> { if (JewelryEquipment.curiosActive()) CuriosSlots.display(mc.player, true, piece(JewelryDefinitions.client(), 0)); }
            case 142 -> { if (JewelryEquipment.curiosActive()) capture(mc, "cosmetic", 2); }
            case 144 -> {
                if (JewelryEquipment.curiosActive()) CuriosSlots.display(mc.player, true, ItemStack.EMPTY);
                equip(mc, 0);
            }
            case 160 -> capture(mc, "cleared", 0);
            case 162 -> observe(mc);
            case 194 -> {
                ClientSmokeTest.checks.put("layer_tracking_remote", mask(mc.level.getPlayerByUUID(REMOTE)) == 31);
                ClientSmokeTest.shot(mc, "smoketest_layer_observer");
            }
            case 196 -> removeWearer(mc);
            case 207 -> {
                ClientSmokeTest.checks.put("layer_remote_departed", mc.level.getPlayerByUUID(REMOTE) == null);
                mc.options.setCameraType(camera);
                mc.options.fov().set(fov);
                mc.options.hideGui = hideGui;
                return true;
            }
        }
        return false;
    }

    // Keep optional classes out of the no-Curios client's linkage path. The cosmetic and hidden
    // inputs exercise local presentation, while the five functional slots always come from the server.
    private static final class CuriosSlots {
        private static top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler slots(Player player, int index) {
            return top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(player)
                    .orElseThrow(IllegalStateException::new).getStacksHandler(SlotType.forIndex(index).id()).orElseThrow();
        }

        static void set(Player player, int index, ItemStack stack) {
            slots(player, index).getStacks().setStackInSlot(index == 1 ? 1 : 0, stack);
        }

        static boolean occupied(Player player, int index) {
            return !slots(player, index).getStacks().getStackInSlot(index == 1 ? 1 : 0).isEmpty();
        }

        static void display(Player player, boolean visible, ItemStack replacement) {
            var ring = slots(player, 1);
            ring.getRenders().set(1, visible);
            ring.getCosmeticStacks().setStackInSlot(1, replacement);
        }
    }
}

package probe;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;

public class SyncTest implements FabricClientGameTest {
    BlockPos pos;
    public void runTest(ClientGameTestContext c) {
        try (var world = c.worldBuilder().create()) {
            c.waitFor(mc -> mc.player != null && mc.level != null, 600);
            c.runOnClient(mc -> {
                pos = mc.player.blockPosition().offset(2, 1, 0);
                var server = mc.getSingleplayerServer();
                server.execute(() -> server.overworld().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
            });
            c.waitFor(mc -> mc.level.getBlockState(pos).is(Blocks.STONE), 200);
            c.runOnClient(mc -> {
                mc.level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                System.out.println("PROBE initial=" + mc.level.getBlockState(pos));
                mc.getConnection().sendCommand("ghost");
            });
            c.waitTicks(115);
            c.runOnClient(mc -> {
                System.out.println("PROBE ghost=" + mc.level.getBlockState(pos));
                if (!mc.player.getMainHandItem().isEmpty()) throw new AssertionError("hand");
                mc.getConnection().send(new ServerboundUseItemOnPacket(InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.WEST, pos, false), 0));
            });
            c.waitTicks(15);
            c.runOnClient(mc -> {
                System.out.println("PROBE use=" + mc.level.getBlockState(pos));
                System.out.println("PROBE destroy=" + mc.gameMode.destroyBlock(pos));
            });
            c.waitTicks(15);
            c.runOnClient(mc -> {
                System.out.println("PROBE automatic=" + mc.level.getBlockState(pos));
                var server = mc.getSingleplayerServer();
                server.execute(() -> System.out.println("PROBE server=" + server.overworld().getBlockState(pos)));
            });
            c.waitTicks(5);
            // Put a real support block behind the missing one. Click its near face.
            c.runOnClient(mc -> {
                var server = mc.getSingleplayerServer();
                server.execute(() -> server.overworld().setBlockAndUpdate(pos.east(), Blocks.STONE.defaultBlockState()));
            });
            c.waitFor(mc -> mc.level.getBlockState(pos.east()).is(Blocks.STONE), 200);
            c.runOnClient(mc -> {
                mc.level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                var hit = new BlockHitResult(Vec3.atCenterOf(pos.east()).add(-0.5, 0, 0),
                    Direction.WEST, pos.east(), false);
                mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
            });
            c.waitTicks(15);
            c.runOnClient(mc -> {
                System.out.println("PROBE neighbor=" + mc.level.getBlockState(pos));
                if (!mc.level.getBlockState(pos).is(Blocks.STONE)) throw new AssertionError("Missing update");
            });
        }
    }
}

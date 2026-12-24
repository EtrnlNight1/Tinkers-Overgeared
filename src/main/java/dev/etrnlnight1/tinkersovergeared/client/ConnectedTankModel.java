package dev.etrnlnight1.tinkersovergeared.client;

import dev.etrnlnight1.tinkersovergeared.TinkersOvergeared;
import dev.etrnlnight1.tinkersovergeared.tank.TankShape;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Chunk-baked outer shell and inner walls. Only the liquid needs per-frame rendering. */
@EventBusSubscriber(modid = TinkersOvergeared.MOD_ID, value = Dist.CLIENT)
public final class ConnectedTankModel extends BakedModelWrapper<BakedModel> {
    public static final ModelProperty<TankShape> SHAPE = new ModelProperty<>();
    private record Tile(Direction face, String name) {}
    private final Map<Tile, List<BakedQuad>> panels;

    private ConnectedTankModel(BakedModel original, Map<Tile, List<BakedQuad>> panels) {
        super(original);
        this.panels = panels;
    }

    @SubscribeEvent
    public static void bake(ModelEvent.ModifyBakingResult event) {
        for (String kind : List.of("seared", "scorched")) {
            var block = ResourceLocation.fromNamespaceAndPath("tconstruct", kind + "_fuel_tank");
            var tiles = new HashMap<Tile, List<BakedQuad>>();
            var bakery = new FaceBakery();
            Function<String, TextureAtlasSprite> sprite = name -> event.getTextureGetter().apply(
                    new Material(InventoryMenu.BLOCK_ATLAS, ResourceLocation.fromNamespaceAndPath(
                            TinkersOvergeared.MOD_ID, "block/tank/" + kind + "/" + name)));
            for (var face : Direction.values()) {
                if (face.getAxis().isVertical()) {
                    for (int w = 1; w <= TankShape.MAX_SIDE; w++) for (int d = 1; d <= TankShape.MAX_SIDE; d++)
                        for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) {
                            var tile = new Tile(face, lid(w, d, x, z));
                            tiles.put(tile, panel(bakery, face, sprite.apply(tile.name())));
                        }
                } else {
                    for (int mask = 1; mask < 16; mask++) {
                        var tile = new Tile(face, "side_" + mask);
                        tiles.put(tile, panel(bakery, face, sprite.apply(tile.name())));
                    }
                }
            }
            event.getModels().replaceAll((key, original) -> key.id().equals(block) && !key.variant().equals("inventory")
                    ? new ConnectedTankModel(original, tiles) : original);
        }
    }

    private static String lid(int width, int depth, int x, int z) {
        return "lid_" + width + "x" + depth + "_" + x + "_" + z;
    }

    private static List<BakedQuad> panel(FaceBakery bakery, Direction face, TextureAtlasSprite sprite) {
        var from = new Vector3f();
        var to = new Vector3f(16);
        var outside = quad(bakery, from, to, face, sprite, new float[]{0, 0, 16, 16});
        // Inward-facing quads keep the opposite frame visible through an empty window.
        int axis = switch (face.getAxis()) { case X -> 0; case Y -> 1; case Z -> 2; };
        if (face.getAxisDirection() == Direction.AxisDirection.POSITIVE) from.setComponent(axis, 15.9f);
        else to.setComponent(axis, .1f);
        float[] uv = face.getAxis().isVertical() ? new float[]{0, 16, 16, 0} : new float[]{16, 0, 0, 16};
        return List.of(outside, quad(bakery, from, to, face.getOpposite(), sprite, uv));
    }

    private static BakedQuad quad(FaceBakery bakery, Vector3f from, Vector3f to, Direction face,
                                  TextureAtlasSprite sprite, float[] uv) {
        return bakery.bakeQuad(from, to, new BlockElementFace(null, -1, "", new BlockFaceUV(uv, 0)),
                sprite, face, BlockModelRotation.X0_Y0, null, true);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand,
                                    ModelData data, @Nullable RenderType renderType) {
        TankShape s = data.get(SHAPE);
        if (s == null || s.size() == 1) return super.getQuads(state, side, rand, data, renderType);
        if (side != null || renderType != null && renderType != RenderType.cutout()) return List.of();
        var result = new ArrayList<BakedQuad>(10);
        for (var face : Direction.values()) {
            if (!s.outside(face)) continue;
            String name;
            if (face.getAxis().isVertical()) {
                name = lid(s.width(), s.depth(), s.x(), face == Direction.UP ? s.z() : s.depth()-1-s.z());
            } else {
                int span = face.getAxis() == Direction.Axis.Z ? s.width() : s.depth();
                int u = switch (face) {
                    case SOUTH -> s.x();
                    case NORTH -> span - 1 - s.x();
                    case WEST -> s.z();
                    default -> span - 1 - s.z();
                };
                int mask = (u == 0 ? 1 : 0) | (u == span-1 ? 2 : 0)
                        | (s.y() == 0 ? 4 : 0) | (s.y() == s.height()-1 ? 8 : 0);
                if (mask == 0) continue;
                name = "side_" + mask;
            }
            result.addAll(panels.get(new Tile(face, name)));
        }
        return result;
    }
}

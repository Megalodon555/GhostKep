package com.ghostkep;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@Mod(modid = GhostkepMod.MODID, version = GhostkepMod.VERSION)
@SideOnly(Side.CLIENT)
public class GhostkepMod {
    public static final String MODID = "ghostkep";
    public static final String VERSION = "2.3";

    private static KeyBinding ghostBlockKey;
    private static KeyBinding openGuiKey;
    private static boolean openGuiRequested;
    private static boolean restorePending;
    private static final Map<BlockPos, GhostBlock> GHOST_BLOCKS = new LinkedHashMap<BlockPos, GhostBlock>();
    private static World trackedWorld;
    private static boolean wasClearKeyDown;
    private static boolean wasEspKeyDown;
    private static boolean wasAutoClearKeyDown;

    public static boolean espEnabled;
    public static boolean fullMode;
    public static boolean seeThrough;
    public static boolean autoClearEnabled;
    public static int outlineColor = 0xFF5C5C;
    public static int fillColor = 0x55AAFF;
    public static int autoClearDistance = 32;
    public static int clearKey;
    public static int espKey;
    public static int autoClearKey;

    private static final Set<String> excludedBlocks = new HashSet<String>();
    private static Configuration config;

    private static class GhostBlock {
        private final IBlockState state;
        private final NBTTagCompound tileData;

        private GhostBlock(IBlockState state, NBTTagCompound tileData) {
            this.state = state;
            this.tileData = tileData;
        }
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        config = new Configuration(event.getSuggestedConfigurationFile());
        config.load();
        excludedBlocks.addAll(Arrays.asList(config.getStringList("excludedBlocks", "general",
            new String[] {"minecraft:chest", "minecraft:trapped_chest", "minecraft:lever", "minecraft:skull"},
            "Block registry names that cannot be turned into ghost blocks.")));
        if (config.hasChanged()) {
            config.save();
        }
        ghostBlockKey = new KeyBinding("key.ghostblock", Keyboard.KEY_G, "key.categories.ghostkep");
        openGuiKey = new KeyBinding("key.opengui", Keyboard.KEY_O, "key.categories.ghostkep");
        ClientRegistry.registerKeyBinding(ghostBlockKey);
        ClientRegistry.registerKeyBinding(openGuiKey);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
        ClientCommandHandler.instance.registerCommand(new GhostkepCommand());
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        Minecraft mc = Minecraft.getMinecraft();
        if (openGuiRequested) {
            openGuiRequested = false;
            if (mc.currentScreen == null) {
                mc.displayGuiScreen(new GhostkepGui());
            }
        }

        if (trackedWorld != mc.theWorld) {
            trackedWorld = mc.theWorld;
            GHOST_BLOCKS.clear();
            restorePending = false;
        }

        if (mc.currentScreen == null && ghostBlockKey.isPressed()) {
            createGhostBlock();
        }
        if (mc.currentScreen == null && openGuiKey.isPressed()) {
            mc.displayGuiScreen(new GhostkepGui());
        }

        boolean acceptingBinds = mc.currentScreen == null;
        boolean clearDown = acceptingBinds && isKeyDown(clearKey);
        boolean espDown = acceptingBinds && isKeyDown(espKey);
        boolean autoClearDown = acceptingBinds && isKeyDown(autoClearKey);
        boolean clearPressed = clearDown && !wasClearKeyDown;
        boolean espPressed = espDown && !wasEspKeyDown;
        boolean autoClearPressed = autoClearDown && !wasAutoClearKeyDown;
        wasClearKeyDown = clearDown;
        wasEspKeyDown = espDown;
        wasAutoClearKeyDown = autoClearDown;

        if (clearPressed) {
            clearGhostBlocks();
        }
        if (espPressed) {
            espEnabled = !espEnabled;
        }
        if (autoClearPressed) {
            autoClearEnabled = !autoClearEnabled;
        }

        if (restorePending) {
            clearGhostBlocks();
        }
        if (autoClearEnabled && mc.thePlayer != null) {
            double maxDistanceSq = (double) autoClearDistance * autoClearDistance;
            Iterator<Map.Entry<BlockPos, GhostBlock>> iterator = GHOST_BLOCKS.entrySet().iterator();
            while (iterator.hasNext()) {
                Map.Entry<BlockPos, GhostBlock> entry = iterator.next();
                BlockPos pos = entry.getKey();
                if (pos.distanceSq(mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ) > maxDistanceSq
                    && restoreBlock(mc.theWorld, pos, entry.getValue())) {
                    iterator.remove();
                }
            }
        }
    }

    private boolean isKeyDown(int keyCode) {
        return keyCode > 0 && Keyboard.isCreated() && Keyboard.isKeyDown(keyCode);
    }

    @SubscribeEvent
    public void onChunkUnload(ChunkEvent.Unload event) {
        if (event.world != trackedWorld) {
            return;
        }
        int chunkX = event.getChunk().xPosition;
        int chunkZ = event.getChunk().zPosition;
        Iterator<BlockPos> iterator = GHOST_BLOCKS.keySet().iterator();
        while (iterator.hasNext()) {
            BlockPos pos = iterator.next();
            if ((pos.getX() >> 4) == chunkX && (pos.getZ() >> 4) == chunkZ) {
                iterator.remove();
            }
        }
    }

    private void createGhostBlock() {
        Minecraft mc = Minecraft.getMinecraft();
        World world = mc.theWorld;
        if (world == null || mc.objectMouseOver == null ||
            mc.objectMouseOver.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            return;
        }

        BlockPos pos = mc.objectMouseOver.getBlockPos();
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();

        if (block != Blocks.air && !isBlockExcluded(block)) {
            TileEntity tile = world.getTileEntity(pos);
            NBTTagCompound data = null;
            if (tile != null) {
                data = new NBTTagCompound();
                tile.writeToNBT(data);
            }
            if (world.setBlockToAir(pos)) {
                GHOST_BLOCKS.put(pos, new GhostBlock(state, data));
            }
        }
    }

    public static void clearGhostBlocks() {
        World world = Minecraft.getMinecraft().theWorld;
        if (world == null || world != trackedWorld) {
            GHOST_BLOCKS.clear();
            restorePending = false;
            return;
        }
        Iterator<Map.Entry<BlockPos, GhostBlock>> iterator = GHOST_BLOCKS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<BlockPos, GhostBlock> entry = iterator.next();
            if (restoreBlock(world, entry.getKey(), entry.getValue())) {
                iterator.remove();
            }
        }
        restorePending = !GHOST_BLOCKS.isEmpty();
    }

    private static boolean restoreBlock(World world, BlockPos pos, GhostBlock ghost) {
        if (world == null || !world.isBlockLoaded(pos)) {
            return false;
        }
        if (world.getBlockState(pos).getBlock() != Blocks.air) {
            return true;
        }
        if (!world.setBlockState(pos, ghost.state, 3)) {
            return false;
        }
        if (ghost.tileData != null) {
            TileEntity tile = world.getTileEntity(pos);
            if (tile != null) {
                tile.readFromNBT((NBTTagCompound) ghost.tileData.copy());
                tile.markDirty();
                world.markBlockForUpdate(pos);
            }
        }
        return true;
    }

    public static void requestGuiOpen() {
        openGuiRequested = true;
    }

    public static int getGhostBlockCount() {
        return GHOST_BLOCKS.size();
    }

    public static Iterable<BlockPos> getGhostBlocks() {
        return GHOST_BLOCKS.keySet();
    }

    public static boolean isBlockExcluded(Block block) {
        return excludedBlocks.contains(Block.blockRegistry.getNameForObject(block).toString());
    }

    public static void toggleExcludedBlock(Block block) {
        String name = Block.blockRegistry.getNameForObject(block).toString();
        if (!excludedBlocks.remove(name)) {
            excludedBlocks.add(name);
        }
        String[] names = excludedBlocks.toArray(new String[excludedBlocks.size()]);
        Arrays.sort(names);
        config.get("general", "excludedBlocks", new String[0]).set(names);
        config.save();
    }

    @SubscribeEvent
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        if (!espEnabled || GHOST_BLOCKS.isEmpty()) {
            return;
        }

        Minecraft mc = Minecraft.getMinecraft();
        Entity viewer = mc.getRenderViewEntity();
        if (viewer == null || mc.theWorld != trackedWorld) {
            return;
        }

        double cameraX = viewer.lastTickPosX + (viewer.posX - viewer.lastTickPosX) * event.partialTicks;
        double cameraY = viewer.lastTickPosY + (viewer.posY - viewer.lastTickPosY) * event.partialTicks;
        double cameraZ = viewer.lastTickPosZ + (viewer.posZ - viewer.lastTickPosZ) * event.partialTicks;

        GL11.glPushMatrix();
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDepthMask(false);
        if (seeThrough) {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
        }

        for (BlockPos pos : GHOST_BLOCKS.keySet()) {
            double x = pos.getX() - cameraX;
            double y = pos.getY() - cameraY;
            double z = pos.getZ() - cameraZ;
            if (fullMode) {
                drawFilledBox(x, y, z, fillColor);
            } else {
                drawOutlinedBox(x, y, z, outlineColor);
            }
        }

        if (seeThrough) {
            GL11.glEnable(GL11.GL_DEPTH_TEST);
        }
        GL11.glDepthMask(true);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glLineWidth(1.0F);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GL11.glPopMatrix();
    }

    private static void setColor(int color, float alpha) {
        GL11.glColor4f(
            ((color >> 16) & 255) / 255.0F,
            ((color >> 8) & 255) / 255.0F,
            (color & 255) / 255.0F,
            alpha
        );
    }

    private static void drawOutlinedBox(double x, double y, double z, int color) {
        setColor(color, 1.0F);
        GL11.glLineWidth(2.0F);
        GL11.glBegin(GL11.GL_LINES);
        vertex(x, y, z); vertex(x + 1, y, z);
        vertex(x + 1, y, z); vertex(x + 1, y + 1, z);
        vertex(x + 1, y + 1, z); vertex(x, y + 1, z);
        vertex(x, y + 1, z); vertex(x, y, z);
        vertex(x, y, z + 1); vertex(x + 1, y, z + 1);
        vertex(x + 1, y, z + 1); vertex(x + 1, y + 1, z + 1);
        vertex(x + 1, y + 1, z + 1); vertex(x, y + 1, z + 1);
        vertex(x, y + 1, z + 1); vertex(x, y, z + 1);
        vertex(x, y, z); vertex(x, y, z + 1);
        vertex(x + 1, y, z); vertex(x + 1, y, z + 1);
        vertex(x + 1, y + 1, z); vertex(x + 1, y + 1, z + 1);
        vertex(x, y + 1, z); vertex(x, y + 1, z + 1);
        GL11.glEnd();
    }

    private static void drawFilledBox(double x, double y, double z, int color) {
        setColor(color, 0.28F);
        GL11.glBegin(GL11.GL_QUADS);
        vertex(x, y, z); vertex(x + 1, y, z); vertex(x + 1, y + 1, z); vertex(x, y + 1, z);
        vertex(x, y, z + 1); vertex(x, y + 1, z + 1); vertex(x + 1, y + 1, z + 1); vertex(x + 1, y, z + 1);
        vertex(x, y, z); vertex(x, y, z + 1); vertex(x + 1, y, z + 1); vertex(x + 1, y, z);
        vertex(x, y + 1, z); vertex(x + 1, y + 1, z); vertex(x + 1, y + 1, z + 1); vertex(x, y + 1, z + 1);
        vertex(x, y, z); vertex(x, y + 1, z); vertex(x, y + 1, z + 1); vertex(x, y, z + 1);
        vertex(x + 1, y, z); vertex(x + 1, y, z + 1); vertex(x + 1, y + 1, z + 1); vertex(x + 1, y + 1, z);
        GL11.glEnd();
    }

    private static void vertex(double x, double y, double z) {
        GL11.glVertex3d(x, y, z);
    }
}

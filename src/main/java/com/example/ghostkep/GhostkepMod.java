package com.example.ghostkep;

import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockLever;
import net.minecraft.block.BlockSkull;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

@Mod(modid = GhostkepMod.MODID, version = GhostkepMod.VERSION)
public class GhostkepMod {
    public static final String MODID = "ghostkep";
    public static final String VERSION = "2.0";

    private static KeyBinding ghostBlockKey;

    // Lista bloków wykluczonych
    private static final Set<Class<? extends Block>> EXCLUDED_BLOCKS = new HashSet<Class<? extends Block>>(Arrays.asList(
        BlockChest.class, // Skrzynie
        BlockLever.class, // Dźwignie
        BlockSkull.class // Głowy
	));

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        // Initialize key binding
        ghostBlockKey = new KeyBinding("key.ghostblock", Keyboard.KEY_G, "key.categories.gameplay");
        ClientRegistry.registerKeyBinding(ghostBlockKey);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        // Register event handler
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        // Check if the key is pressed
        if (ghostBlockKey.isPressed()) {
            createGhostBlock();
        }
    }

    private void createGhostBlock() {
        Minecraft mc = Minecraft.getMinecraft();
        World world = mc.theWorld;
        BlockPos pos = mc.objectMouseOver.getBlockPos();

        if (world != null && pos != null) {
            Block block = world.getBlockState(pos).getBlock();

            // Sprawdź, czy blok jest wykluczony
            if (!isBlockExcluded(block)) {
                // Simulate block removal on the client side
                world.setBlockToAir(pos);
            }
        }
    }

    private boolean isBlockExcluded(Block block) {
        // Sprawdza, czy typ bloku znajduje się na liście wykluczeń
        for (Class<? extends Block> excludedClass : EXCLUDED_BLOCKS) {
            if (excludedClass.isInstance(block)) {
                return true;
            }
        }
        return false;
    }
}

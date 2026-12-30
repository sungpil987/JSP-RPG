package kr.jsp.rpg.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.Identifier;
import net.minecraft.text.Text;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import org.lwjgl.glfw.GLFW;

public final class JspClient implements ClientModInitializer {
    static final Identifier CHANNEL=new Identifier("jsp","rpg_ui");
    static final RpgData DATA=new RpgData();
    static final RpgHudConfig HUD=RpgHudConfig.load();
    private static KeyBinding menuKey;
    private static int ticks;

    static void travelRegion(String id){
        var client=net.minecraft.client.MinecraftClient.getInstance();
        if(client.getNetworkHandler()==null)return;
        PacketByteBuf request=PacketByteBufs.create();request.writeString("TRAVEL|"+id);
        ClientPlayNetworking.send(CHANNEL,request);
    }

    static void openDungeonMenu(){
        var client=net.minecraft.client.MinecraftClient.getInstance();
        if(client.getNetworkHandler()==null)return;
        PacketByteBuf request=PacketByteBufs.create();request.writeString("DUNGEON");
        ClientPlayNetworking.send(CHANNEL,request);
    }

    static void equipInventorySlot(int slot){
        var client=net.minecraft.client.MinecraftClient.getInstance();
        if(client.getNetworkHandler()==null||slot<0||slot>=36)return;
        PacketByteBuf request=PacketByteBufs.create();request.writeString("EQUIP|"+slot);
        ClientPlayNetworking.send(CHANNEL,request);
    }

    static void unequipEquipmentSlot(int slot){
        var client=net.minecraft.client.MinecraftClient.getInstance();
        if(client.getNetworkHandler()==null||slot<0||slot>7)return;
        PacketByteBuf request=PacketByteBufs.create();request.writeString("UNEQUIP|"+slot);
        ClientPlayNetworking.send(CHANNEL,request);
    }
    static void toggleGearLock(int slot){
        var client=net.minecraft.client.MinecraftClient.getInstance();
        if(client.getNetworkHandler()==null||slot<0||slot>=36)return;
        PacketByteBuf request=PacketByteBufs.create();request.writeString("LOCK|"+slot);
        ClientPlayNetworking.send(CHANNEL,request);
    }

    @Override public void onInitializeClient(){
        menuKey=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.jsp_rpg.menu",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_J,"category.jsp_rpg.ui"));
        ClientPlayNetworking.registerGlobalReceiver(CHANNEL,(client,handler,buf,responder)->{
            String payload=buf.readString(32767);
            client.execute(()->DATA.accept(payload));
        });
        ClientTickEvents.END_CLIENT_TICK.register(client->{
            while(menuKey.wasPressed())if(client.currentScreen==null)client.setScreen(new RpgScreen());
            if(client.getNetworkHandler()!=null&&++ticks%40==0){
                PacketByteBuf legacy=PacketByteBufs.create();legacy.writeString("SYNC");
                ClientPlayNetworking.send(CHANNEL,legacy);
                PacketByteBuf compatible=PacketByteBufs.create();compatible.writeString("SYNC2");
                ClientPlayNetworking.send(CHANNEL,compatible);
                PacketByteBuf regions=PacketByteBufs.create();regions.writeString("SYNC3");
                ClientPlayNetworking.send(CHANNEL,regions);
                PacketByteBuf extended=PacketByteBufs.create();extended.writeString("SYNC6");
                ClientPlayNetworking.send(CHANNEL,extended);
                PacketByteBuf newest=PacketByteBufs.create();newest.writeString("SYNC7");
                ClientPlayNetworking.send(CHANNEL,newest);
            }
        });
        HudRenderCallback.EVENT.register((context,tickDelta)->{
            var client=net.minecraft.client.MinecraftClient.getInstance();
            if(client.player!=null&&client.world!=null)RpgHud.render(context,client.getWindow().getScaledWidth(),client.getWindow().getScaledHeight(),DATA,HUD);
        });
    }
}

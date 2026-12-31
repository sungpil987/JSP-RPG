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
    static String[] trails;
    static ContractJournal[] contracts;
    static final TrailGuide guide=new TrailGuide();
    static int[] book;
    static ForgeQuote quote;
    static void forge(String command){
        quote=null;
        var client=net.minecraft.client.MinecraftClient.getInstance();
        if(!DATA.connected||client.getNetworkHandler()==null||!ClientPlayNetworking.canSend(CHANNEL))return;
        PacketByteBuf request=PacketByteBufs.create();
        request.writeString(command);
        ClientPlayNetworking.send(CHANNEL,request);
    }
    static void requestBook(){
        var client=net.minecraft.client.MinecraftClient.getInstance();
        if(!DATA.connected||client.getNetworkHandler()==null||!ClientPlayNetworking.canSend(CHANNEL))return;
        PacketByteBuf request=PacketByteBufs.create();
        request.writeString("BOOK1");
        ClientPlayNetworking.send(CHANNEL,request);
    }
    static RpgData DATA=new RpgData();
    static final RpgHudConfig HUD=RpgHudConfig.load();
    private static KeyBinding menuKey;
    private static final KeyBinding[] skills=new KeyBinding[4];
    static SkillBar bar;
    static final CombatPanel combat=new CombatPanel();
    private static boolean focusSent;
    private static int heartbeat;
    private static net.minecraft.client.world.ClientWorld lastWorld;

    private static void updateCombat(net.minecraft.client.MinecraftClient client){
        if(lastWorld!=client.world){
            guide.leaveWorld();
            lastWorld=client.world;
            combat.clear();
        }
        boolean enabled=HUD.showCombat&&DATA.connected&&client.player!=null&&!client.player.isDead();
        if(!enabled)combat.clear();
        if(!ClientPlayNetworking.canSend(CHANNEL))return;
        if(enabled!=focusSent||(enabled&&++heartbeat>=40)){
            PacketByteBuf message=PacketByteBufs.create();
            message.writeString(enabled?"FOCUS1":"FOCUS0");
            ClientPlayNetworking.send(CHANNEL,message);
            focusSent=enabled;
            heartbeat=0;
        }
    }
    static long now(){return System.nanoTime()/1_000_000L;}
    static String keyName(int i){return skills[i].getBoundKeyLocalizedText().getString();}

    private static void handleSkills(net.minecraft.client.MinecraftClient client){
        for(int i=0;i<skills.length;i++){
            boolean pressed=false;
            while(skills[i].wasPressed())pressed=true;
            if(!pressed||client.currentScreen!=null||client.player==null||!DATA.connected
                    ||bar==null||!bar.fresh(now())||!ClientPlayNetworking.canSend(CHANNEL))continue;
            PacketByteBuf input=PacketByteBufs.create();
            input.writeString("CAST|"+i);
            ClientPlayNetworking.send(CHANNEL,input);
        }
    }
    private static int ticks, silence;
    private static net.minecraft.client.network.ClientPlayNetworkHandler session;

    static void travelRegion(String id){
        var client=net.minecraft.client.MinecraftClient.getInstance();
        if(client.getNetworkHandler()==null||!DATA.connected||!ClientPlayNetworking.canSend(CHANNEL))return;
        PacketByteBuf request=PacketByteBufs.create();request.writeString("TRAVEL|"+id);
        ClientPlayNetworking.send(CHANNEL,request);
    }

    static void openDungeonMenu(){
        var client=net.minecraft.client.MinecraftClient.getInstance();
        if(client.getNetworkHandler()==null||!DATA.connected||!ClientPlayNetworking.canSend(CHANNEL))return;
        PacketByteBuf request=PacketByteBufs.create();request.writeString("DUNGEON");
        ClientPlayNetworking.send(CHANNEL,request);
    }

    static void equipInventorySlot(int slot){
        var client=net.minecraft.client.MinecraftClient.getInstance();
        if(client.getNetworkHandler()==null||!DATA.connected||!ClientPlayNetworking.canSend(CHANNEL)||slot<0||slot>=36)return;
        String token=DATA.selectionToken(slot);if(token.isEmpty())return;
        PacketByteBuf request=PacketByteBufs.create();request.writeString("EQUIP2|"+slot+"|"+token);
        ClientPlayNetworking.send(CHANNEL,request);
    }

    static void unequipEquipmentSlot(int slot){
        var client=net.minecraft.client.MinecraftClient.getInstance();
        if(client.getNetworkHandler()==null||!DATA.connected||!ClientPlayNetworking.canSend(CHANNEL)||slot<0||slot>7)return;
        PacketByteBuf request=PacketByteBufs.create();request.writeString("UNEQUIP|"+slot);
        ClientPlayNetworking.send(CHANNEL,request);
    }
    static void toggleGearLock(int slot){
        var client=net.minecraft.client.MinecraftClient.getInstance();
        if(client.getNetworkHandler()==null||!DATA.connected||!ClientPlayNetworking.canSend(CHANNEL)||slot<0||slot>=36)return;
        PacketByteBuf request=PacketByteBufs.create();request.writeString("LOCK|"+slot);
        ClientPlayNetworking.send(CHANNEL,request);
    }

    @Override public void onInitializeClient(){
        menuKey=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.jsp_rpg.menu",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_J,"category.jsp_rpg.ui"));
        int[] defaults={GLFW.GLFW_KEY_R,GLFW.GLFW_KEY_G,GLFW.GLFW_KEY_V,GLFW.GLFW_KEY_X};
        for(int i=0;i<skills.length;i++){
            skills[i]=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.jsp_rpg.skill"+i,
                InputUtil.Type.KEYSYM,defaults[i],"category.jsp_rpg.ui"));
        }
        ClientPlayNetworking.registerGlobalReceiver(CHANNEL,(client,handler,buf,responder)->{
            String payload=buf.readString(32767);
            client.execute(()->{
                if(client.getNetworkHandler()!=handler || session!=handler)return;
                if(payload.startsWith("FORGE1|")||payload.startsWith("FORGE2|")){
                    quote=ForgeQuote.parse(payload);
                    return;
                }
                if(payload.startsWith("LOAD1|")){
                    if(DATA.connected)DATA.acceptLoadout(payload);
                    return;
                }
                if(payload.startsWith("BOOK1|")){
                    int[] nextBook=MonsterBook.parse(payload);
                    if(nextBook!=null)book=nextBook;
                    return;
                }
                if(payload.startsWith("CON1|")){
                    if(DATA.connected)contracts=ContractJournal.parse(payload);
                    return;
                }
                if(payload.startsWith("NAV1|")||payload.startsWith("INN1|")){
                    if(DATA.connected)guide.accept(payload);
                    return;
                }
                if(payload.startsWith("TRAIL1|")){
                    String[] fields=payload.split("\\|",-1);
                    if(fields.length==10)trails=fields;
                    return;
                }
                if(payload.startsWith("TARGET1")||payload.startsWith("HIT1|")){
                    if(focusSent&&HUD.showCombat)combat.accept(payload,now());
                    return;
                }
                if(payload.startsWith("SK1|")){
                    SkillBar update=SkillBar.parse(payload,now());
                    if(update!=null)bar=update;
                    return;
                }
                RpgData next=new RpgData();
                next.accept(payload);
                if(next.connected){DATA=next;silence=0;}
            });
        });
        ClientTickEvents.END_CLIENT_TICK.register(client->{
            var current=client.getNetworkHandler();
            if(session!=current){
                session=current;
                guide.clear();contracts=null;trails=null;book=null;quote=null;
                focusSent=false;
                heartbeat=0;
                lastWorld=null;
                combat.clear();
                bar=null;
                DATA=new RpgData();
                ticks=silence=0;
            }
            if(current==null)return;
            if(DATA.connected&&++silence>=100){guide.clear();contracts=null;trails=null;book=null;quote=null;DATA=new RpgData();bar=null;}
            updateCombat(client);
            if(client.player!=null)guide.route(client.player.getX(),client.player.getY(),client.player.getZ());
            handleSkills(client);
            while(menuKey.wasPressed())if(client.currentScreen==null)client.setScreen(new RpgScreen());
            if(ClientPlayNetworking.canSend(CHANNEL)&&ticks++%10==0){
                PacketByteBuf newest=PacketByteBufs.create();newest.writeString("SYNC7");
                ClientPlayNetworking.send(CHANNEL,newest);
            }
        });
        HudRenderCallback.EVENT.register((context,tickDelta)->{
            var client=net.minecraft.client.MinecraftClient.getInstance();
            if(DATA.connected&&client.player!=null&&client.world!=null&&!client.options.hudHidden)RpgHud.render(context,client.getWindow().getScaledWidth(),client.getWindow().getScaledHeight(),DATA,HUD);
        });
    }
}

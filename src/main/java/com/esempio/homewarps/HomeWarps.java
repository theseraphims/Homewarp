package com.esempio.homewarps;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.world.Teleporter;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.WorldServer;

// acceptableRemoteVersions = "*": i client non devono installare la mod
@Mod(modid = "homewarps", name = "HomeWarps", version = "1.0", acceptableRemoteVersions = "*")
public class HomeWarps {

    private static final int MAX_HOME = 3;
    private static final String FILE = "homewarps";

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent e) {
        for (String n : new String[] { "sethome", "home", "delhome", "homes",
                                       "setwarp", "warp", "delwarp", "warps" }) {
            e.registerServerCommand(new Cmd(n));
        }
    }

    /** Salvataggio nella cartella del mondo (data/homewarps.dat). */
    public static class Data extends WorldSavedData {
        NBTTagCompound root = new NBTTagCompound();

        public Data(String name) { super(name); }

        @Override
        public void readFromNBT(NBTTagCompound tag) {
            root = tag.getCompoundTag("root");
        }

        @Override
        public void writeToNBT(NBTTagCompound tag) {
            tag.setTag("root", root);
        }

        static Data get() {
            WorldServer w = MinecraftServer.getServer().worldServerForDimension(0);
            Data d = (Data) w.mapStorage.loadData(Data.class, FILE);
            if (d == null) {
                d = new Data(FILE);
                w.mapStorage.setData(FILE, d);
            }
            return d;
        }

        NBTTagCompound section(String key) {
            if (!root.hasKey(key)) root.setTag(key, new NBTTagCompound());
            return root.getCompoundTag(key);
        }
    }

    static class Cmd extends CommandBase {
        private final String name;

        Cmd(String name) { this.name = name; }

        private boolean adminOnly() {
            return name.equals("setwarp") || name.equals("delwarp");
        }

        @Override public String getCommandName() { return name; }
        @Override public String getCommandUsage(ICommandSender s) { return "/" + name + " [nome]"; }
        @Override public int getRequiredPermissionLevel() { return adminOnly() ? 2 : 0; }

        @Override
        public boolean canCommandSenderUseCommand(ICommandSender s) {
            if (!(s instanceof EntityPlayerMP)) return false;
            return !adminOnly() || super.canCommandSenderUseCommand(s);
        }

        @Override
        @SuppressWarnings("unchecked")
        public void processCommand(ICommandSender s, String[] args) {
            EntityPlayerMP p = (EntityPlayerMP) s;
            Data data = Data.get();
            boolean warp = name.contains("warp");
            NBTTagCompound list = data.section(warp ? "warps" : "home_" + p.getUniqueID());

            if (name.equals("homes") || name.equals("warps")) {
                say(p, list.func_150296_c().isEmpty() ? "Nessuna posizione salvata."
                        : "Disponibili: " + list.func_150296_c());
                return;
            }

            if (warp && args.length == 0) {
                say(p, "Uso: /" + name + " <nome>");
                return;
            }
            String key = args.length > 0 ? args[0].toLowerCase(java.util.Locale.ROOT) : "home";

            if (name.startsWith("set")) {
                if (!warp && !list.hasKey(key) && list.func_150296_c().size() >= MAX_HOME) {
                    say(p, "Hai raggiunto il limite di " + MAX_HOME + " home.");
                    return;
                }
                NBTTagCompound pos = new NBTTagCompound();
                pos.setInteger("dim", p.dimension);
                pos.setDouble("x", p.posX);
                pos.setDouble("y", p.posY);
                pos.setDouble("z", p.posZ);
                pos.setFloat("yaw", p.rotationYaw);
                pos.setFloat("pitch", p.rotationPitch);
                list.setTag(key, pos);
                data.markDirty();
                say(p, "Salvato: " + key);
            } else if (!list.hasKey(key)) {
                say(p, "Non esiste: " + key);
            } else if (name.startsWith("del")) {
                list.removeTag(key);
                data.markDirty();
                say(p, "Eliminato: " + key);
            } else {
                teleport(p, list.getCompoundTag(key));
                say(p, "Teletrasporto: " + key);
            }
        }
    }

    static void teleport(EntityPlayerMP p, NBTTagCompound pos) {
        int from = p.dimension;
        int to = pos.getInteger("dim");
        p.mountEntity(null);

        if (from != to) {
            MinecraftServer server = MinecraftServer.getServer();
            WorldServer world = server.worldServerForDimension(to);
            server.getConfigurationManager().transferPlayerToDimension(p, to, new NoPortal(world));
            // uscendo dall'End il gioco non reinserisce il giocatore nel mondo
            if (from == 1) {
                world.spawnEntityInWorld(p);
                world.updateEntityWithOptionalForce(p, false);
            }
            p.addExperienceLevel(0); // risincronizza la barra XP
        }

        p.fallDistance = 0;
        p.playerNetServerHandler.setPlayerLocation(pos.getDouble("x"), pos.getDouble("y"),
                pos.getDouble("z"), pos.getFloat("yaw"), pos.getFloat("pitch"));
    }

    /** Cambio dimensione senza creare portali. */
    static class NoPortal extends Teleporter {
        NoPortal(WorldServer w) { super(w); }

        @Override
        public void placeInPortal(Entity e, double x, double y, double z, float yaw) { }
    }

    static void say(EntityPlayerMP p, String msg) {
        p.addChatMessage(new ChatComponentText(msg));
    }
}

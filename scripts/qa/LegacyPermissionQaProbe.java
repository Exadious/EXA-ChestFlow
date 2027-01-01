package de.exadious.chestflow.qa;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.*;

public final class LegacyPermissionQaProbe extends JavaPlugin {
    private final Map<UUID,PermissionAttachment> attachments=new HashMap<>();
    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
        if(sender!=Bukkit.getConsoleSender()||!"isolated-legacy-denials".equals(System.getProperty("chestflow.qa.phase"))||args.length!=3
                ||!Set.of("QAOwning","QAVisitor").contains(args[0])||!args[1].matches("(chestflow|chestlink)\\.[a-z._-]{1,70}")||!Set.of("true","false","unset").contains(args[2]))return false;
        var player=Bukkit.getPlayerExact(args[0]);if(player==null)return false;
        var attachment=attachments.computeIfAbsent(player.getUniqueId(),id->player.addAttachment(this));
        if(args[2].equals("unset"))attachment.unsetPermission(args[1]);else attachment.setPermission(args[1],Boolean.parseBoolean(args[2]));
        player.recalculatePermissions();sender.sendMessage("QA LEGACY PERMISSION "+String.join(" ",args));return true;
    }
}

package de.exadious.chestflow.qa;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** Isolated QA-only lifecycle stimulus, never bundled in the production plugin. */
public final class RecoveryPreviewLifecycleProbe extends JavaPlugin {
    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
        if(sender!=Bukkit.getConsoleSender()||!Bukkit.getOnlinePlayers().isEmpty()||!Boolean.getBoolean("chestflow.qa.preview.lifecycle"))return false;
        if(command.getName().equals("qa-preview-reload-event")){
            Bukkit.getPluginManager().callEvent(new ServerLoadEvent(ServerLoadEvent.LoadType.RELOAD));
            sender.sendMessage("QA PREVIEW RELOAD EVENT DISPATCHED");return true;
        }
        return false;
    }
}

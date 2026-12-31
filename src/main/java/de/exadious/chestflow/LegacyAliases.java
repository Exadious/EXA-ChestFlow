package de.exadious.chestflow;

import java.util.*;
import org.bukkit.command.Command;
import org.bukkit.command.PluginCommand;

/** Remove only our own explicitly disabled legacy aliases at startup. */
final class LegacyAliases {
    private LegacyAliases(){}
    static final Map<String,String> COMMANDS=Map.of("ac","autocraft","cl","chestlink","cpp","chestflow");
    static void remove(Map<String,Command> known,PluginCommand command,String alias,String namespace){
        // Never take over, remove or replace a competing plugin's command.
        known.remove(alias,command);
        known.remove(namespace+":"+alias,command);
        command.getAliases().removeIf(alias::equalsIgnoreCase);
        command.setAliases(command.getAliases().stream().filter(a->!a.equalsIgnoreCase(alias)).toList());
    }
}

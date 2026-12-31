package de.exadious.chestflow;

import java.util.UUID;
import org.bukkit.block.Block;
import org.bukkit.entity.minecart.RideableMinecart;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/** Synchronous pre-conversion veto for native depot integrations.
 * A null cart denotes a proposed spawn. Listeners must not mutate the source,
 * destination or entity; ChestFlow revalidates the grant and slot afterwards.
 */
public final class MinecartDepotEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS=new HandlerList();
    private final UUID network;
    private final Block depot,rail;
    private final RideableMinecart cart;
    private boolean cancelled;
    MinecartDepotEvent(UUID network,Block depot,Block rail,RideableMinecart cart){
        this.network=network;this.depot=depot;this.rail=rail;this.cart=cart;
    }
    public UUID getNetworkId(){return network;}
    public Block getDepot(){return depot;}
    public Block getRail(){return rail;}
    public boolean isCollection(){return cart!=null;}
    public RideableMinecart getCart(){return cart;}
    @Override public boolean isCancelled(){return cancelled;}
    @Override public void setCancelled(boolean value){cancelled=value;}
    @Override public HandlerList getHandlers(){return HANDLERS;}
    public static HandlerList getHandlerList(){return HANDLERS;}
}

package de.exadious.chestflow.qa;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.IOException;
import java.lang.reflect.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** QA-only isolated external-kill pause at real production executor boundaries.
 * Uses the actual local-console-created preview and actual production guard.
 * No test hook in the production artifact; never use on a live server. */
public final class RecoveryResolutionCrashProbe extends JavaPlugin {
    private static Method method(Class<?> cls,String name,Class<?>... args)throws Exception{
        Method m=cls.getDeclaredMethod(name,args);m.setAccessible(true);return m;
    }
    private static Object invoke(Method m,Object receiver,Object... args)throws Exception{
        try{return m.invoke(receiver,args);}
        catch(InvocationTargetException ex){
            Throwable cause=ex.getCause();if(cause instanceof Exception e)throw e;if(cause instanceof Error e)throw e;throw ex;
        }
    }
    private static byte[] optional(Path p)throws IOException{return Files.notExists(p,LinkOption.NOFOLLOW_LINKS)?null:Files.readAllBytes(p);}
    private static String sha(byte[] b)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));}
    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
        if(sender!=Bukkit.getConsoleSender()||!Bukkit.getOnlinePlayers().isEmpty()||!Boolean.getBoolean("chestflow.qa.resolution.crash")
                ||!"explicit-resolution-crash".equals(System.getProperty("chestflow.qa.phase"))||args.length!=1)return false;
        String barrier=args[0];
        if(!Set.of("staged","catalog","receipt","intent-removed","resolution-removed").contains(barrier))return false;
        try{
            Plugin plugin=Bukkit.getPluginManager().getPlugin("EXA-ChestFlow");
            if(plugin==null||!plugin.isEnabled())throw new IOException("Missing actual production plugin");
            Class<?> cls=plugin.getClass(),executor=Class.forName("de.exadious.chestflow.RecoveryResolutionExecutor",true,cls.getClassLoader()),
                    guardType=Class.forName("de.exadious.chestflow.RecoveryResolutionExecutor$Guard",true,cls.getClassLoader());
            Method actualGuard=method(cls,"requireExplicitResolution");invoke(actualGuard,plugin);
            Field pendingPreview=cls.getDeclaredField("pendingRecoveryPreview");pendingPreview.setAccessible(true);
            Object preview=pendingPreview.get(plugin);
            if(preview==null)throw new IOException("Expected actual console preview first");
            pendingPreview.set(plugin,null);
            Class<?> previewClass=preview.getClass();Object plan=invoke(method(previewClass,"plan"),preview);Class<?> planClass=plan.getClass();
            String alignment=invoke(method(planClass,"alignment"),plan).toString();
            byte[] target=(byte[])invoke(method(planClass,"targetCatalog"),plan);
            String targetSha=(String)invoke(method(planClass,"targetCatalogSha256"),plan),playerSha=(String)invoke(method(planClass,"playerFileSha256"),plan),
                    dirtySha=(String)invoke(method(previewClass,"dirtySha256"),preview);
            String challenge=(String)invoke(method(previewClass,"challenge"),preview);
            UUID tx=(UUID)invoke(method(planClass,"transaction"),plan),resolutionId=(UUID)invoke(method(planClass,"resolution"),plan);
            if(!alignment.equals("BEFORE")||Objects.equals(invoke(method(planClass,"originalCatalogSha256"),plan),targetSha))
                throw new IOException("Expected actual mixed exact BEFORE alignment with catalog rewrite");
            Path root=Path.of("").toRealPath(),data=plugin.getDataFolder().toPath().toAbsolutePath().normalize(),
                    state=data.resolve("state.yml"),intent=data.resolve("transfer-intent.pending"),receipt=data.resolve("transfer-completion.last"),resolution=data.resolve("transfer-resolution.pending");
            byte[] prior=optional(receipt);
            getLogger().info("QA EXECUTION EXPECTED target="+targetSha+" player="+playerSha+" dirty="+dirtySha);
            Object pause=Proxy.newProxyInstance(cls.getClassLoader(),new Class<?>[]{guardType},(proxy,m,argv)->{
                if(!m.getName().equals("validate"))throw new IllegalStateException("Unexpected QA guard invocation");
                invoke(actualGuard,plugin);
                boolean staged=Files.exists(resolution),pending=Files.exists(intent),targetPresent=Arrays.equals(target,Files.readAllBytes(state));
                byte[] currentReceipt=optional(receipt);
                String witness=currentReceipt==null?"":new String(currentReceipt,java.nio.charset.StandardCharsets.US_ASCII);
                boolean isResolved=witness.startsWith("version=2\n")&&witness.contains("transaction="+tx+"\n")&&witness.contains("resolution="+resolutionId+"\n")
                        &&witness.contains("state-sha256="+targetSha+"\n")&&witness.contains("player-sha256="+playerSha+"\n");
                boolean at=switch(barrier){
                    case "staged" -> staged&&pending&&!targetPresent&&Arrays.equals(prior,currentReceipt);
                    case "catalog" -> staged&&pending&&targetPresent&&Arrays.equals(prior,currentReceipt);
                    case "receipt" -> staged&&pending&&targetPresent&&isResolved;
                    case "intent-removed" -> staged&&!pending&&targetPresent&&isResolved;
                    case "resolution-removed" -> !staged&&!pending&&targetPresent&&isResolved;
                    default -> false;
                };
                if(at){
                    getLogger().info("QA EXECUTION DURABLE BARRIER "+barrier+" tx="+tx);
                    for(;;)try{Thread.sleep(1000);}catch(InterruptedException ex){throw new IOException("Unexpected interrupted QA pause",ex);}
                }
                return null;
            });
            invoke(method(executor,"stage",Path.class,Path.class,previewClass,String.class,guardType),null,root,state,preview,challenge,pause);
            String frameSha=sha(Files.readAllBytes(resolution));
            invoke(method(executor,"resume",Path.class,Path.class,String.class,guardType),null,root,state,frameSha,pause);
            throw new IOException("Expected external kill did not happen");
        }catch(Exception e){getLogger().log(java.util.logging.Level.SEVERE,"QA FAIL ACTUAL_RESOLUTION_CRASH",e);}
        return true;
    }
}

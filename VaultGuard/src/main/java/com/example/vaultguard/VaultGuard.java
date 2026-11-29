package com.example.vaultguard;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class VaultGuard extends JavaPlugin implements Listener {
    private static final long COMBAT_TIME_MILLIS = 50_000L;
    private final Map<UUID, Long> victimCombatUntil = new ConcurrentHashMap<>();
    private File vaultFolder;

    @Override
    public void onEnable() {
        vaultFolder = new File(getDataFolder(), "vaults");
        if (!vaultFolder.exists() && !vaultFolder.mkdirs()) {
            getLogger().severe("Could not create vault storage folder!");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("VaultGuard enabled.");
    }

    @Override
    public void onDisable() {
        // Save any vaults that are still open during a reload or shutdown.
        for (Player player : Bukkit.getOnlinePlayers()) {
            Inventory top = player.getOpenInventory().getTopInventory();
            if (top.getHolder(false) instanceof VaultHolder holder) {
                saveVault(holder.getOwner(), top);
            }
        }
        victimCombatUntil.clear();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("vault")) {
            return false;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }
        if (args.length != 0) {
            player.sendMessage(ChatColor.RED + "Usage: /vault");
            return true;
        }

        long now = System.currentTimeMillis();
        long until = victimCombatUntil.getOrDefault(player.getUniqueId(), 0L);
        if (until > now) {
            long seconds = (until - now + 999L) / 1000L;
            player.sendMessage(ChatColor.RED + "You cannot use your vault for another "
                    + seconds + " second(s) because you were attacked by a player.");
            return true;
        }
        victimCombatUntil.remove(player.getUniqueId());
        openVault(player);
        return true;
    }

    private void openVault(Player player) {
        UUID owner = player.getUniqueId();
        VaultHolder holder = new VaultHolder(owner);
        Inventory inventory = Bukkit.createInventory(holder, 54, "Personal Vault");
        holder.setInventory(inventory);

        File file = getVaultFile(owner);
        if (file.exists()) {
            YamlConfiguration data = YamlConfiguration.loadConfiguration(file);
            List<?> saved = data.getList("items", new ArrayList<>());
            for (int slot = 0; slot < Math.min(saved.size(), inventory.getSize()); slot++) {
                Object value = saved.get(slot);
                if (value instanceof ItemStack item && item.getType() != Material.AIR) {
                    inventory.setItem(slot, item);
                }
            }
        }
        player.openInventory(inventory);
    }

    private void saveVault(UUID owner, Inventory inventory) {
        YamlConfiguration data = new YamlConfiguration();
        List<ItemStack> items = new ArrayList<>(inventory.getSize());
        for (ItemStack item : inventory.getContents()) {
            items.add(item == null ? null : item.clone());
        }
        data.set("items", items);
        try {
            data.save(getVaultFile(owner));
        } catch (IOException exception) {
            getLogger().severe("Could not save vault for " + owner + ": " + exception.getMessage());
        }
    }

    private File getVaultFile(UUID owner) {
        return new File(vaultFolder, owner + ".yml");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerDamagedByPlayer(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return; // Mobs and non-player entities never create a vault lockout.
        }

        Player attacker = getAttackingPlayer(event.getDamager());
        if (attacker == null || attacker.getUniqueId().equals(victim.getUniqueId())) {
            return;
        }

        // Only the victim is locked out. The attacker can still use their own vault.
        victimCombatUntil.put(victim.getUniqueId(), System.currentTimeMillis() + COMBAT_TIME_MILLIS);
    }

    private Player getAttackingPlayer(Entity damager) {
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile
                && projectile.getShooter() instanceof Player player) {
            return player;
        }
        return null;
    }

    @EventHandler
    public void onVaultClose(InventoryCloseEvent event) {
        Inventory inventory = event.getInventory();
        if (inventory.getHolder(false) instanceof VaultHolder holder) {
            saveVault(holder.getOwner(), inventory);
        }
    }

    @EventHandler
    public void onVaultDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof VaultHolder) {
            // Bukkit handles valid slot movement; this listener intentionally leaves normal
            // inventory interaction enabled so players can store and retrieve their items.
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        Inventory top = player.getOpenInventory().getTopInventory();
        if (top.getHolder(false) instanceof VaultHolder holder) {
            saveVault(holder.getOwner(), top);
            player.closeInventory();
        }
    }
}

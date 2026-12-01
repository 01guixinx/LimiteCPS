package me.seunome.limitecps;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

public class Main extends JavaPlugin implements Listener {

    private final Map<UUID, List<Long>> cliques = new HashMap<>();
    private final Map<UUID, Long> ultimoAviso = new HashMap<>();

    private boolean ativado;
    private int limiteCps;
    private boolean punirKick;
    private boolean verificarBlocos;

    private final String TITULO_MENU = ChatColor.DARK_GRAY + "Configurar LimiteCPS";

    @Override
    public void onEnable() {
        saveDefaultConfig();
        carregarConfig();
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("Plugin LimiteCPS com Menu GUI ativado!");
    }

    private void carregarConfig() {
        ativado = getConfig().getBoolean("ativado", true);
        limiteCps = getConfig().getInt("limite-cps", 28);
        punirKick = getConfig().getBoolean("punir-kick", true);
        verificarBlocos = getConfig().getBoolean("verificar-blocos", false);
    }

    private void salvarConfig() {
        getConfig().set("ativado", ativado);
        getConfig().set("limite-cps", limiteCps);
        getConfig().set("punir-kick", punirKick);
        getConfig().set("verificar-blocos", verificarBlocos);
        saveConfig();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("limitecps")) {
            if (!(sender instanceof Player)) {
                sender.sendMessage("Apenas jogadores podem abrir o menu.");
                return true;
            }
            Player player = (Player) sender;
            if (!player.hasPermission("limitecps.admin") && !player.isOp()) {
                player.sendMessage(ChatColor.RED + "Você não tem permissão para usar este comando.");
                return true;
            }
            abrirMenu(player);
            return true;
        }
        return false;
    }

    public void abrirMenu(Player player) {
        Inventory inv = Bukkit.createInventory(null, 27, TITULO_MENU);

        inv.setItem(10, criarItem(
                ativado ? Material.LIME_WOOL : Material.RED_WOOL,
                ativado ? ChatColor.GREEN + "Plugin: ATIVADO" : ChatColor.RED + "Plugin: DESATIVADO",
                Arrays.asList(ChatColor.GRAY + "Clique para ligar ou desligar", ChatColor.GRAY + "a proteção de CPS.")
        ));

        inv.setItem(12, criarItem(
                Material.RED_STAINED_GLASS_PANE,
                ChatColor.RED + "-1 CPS",
                Collections.singletonList(ChatColor.GRAY + "Clique para diminuir o limite.")
        ));

        inv.setItem(13, criarItem(
                Material.CLOCK,
                ChatColor.GOLD + "Limite Atual: " + ChatColor.WHITE + limiteCps + " CPS",
                Arrays.asList(ChatColor.GRAY + "Use os botões ao lado", ChatColor.GRAY + "para ajustar o valor.")
        ));

        inv.setItem(14, criarItem(
                Material.LIME_STAINED_GLASS_PANE,
                ChatColor.GREEN + "+1 CPS",
                Collections.singletonList(ChatColor.GRAY + "Clique para aumentar o limite.")
        ));

        inv.setItem(16, criarItem(
                punirKick ? Material.IRON_BOOTS : Material.SHIELD,
                punirKick ? ChatColor.YELLOW + "Punição: KICKAR JOGADOR" : ChatColor.AQUA + "Punição: APENAS BLOQUEAR",
                Arrays.asList(ChatColor.GRAY + "Clique para alternar entre", ChatColor.GRAY + "expulsar ou apenas cancelar o hit.")
        ));

        inv.setItem(22, criarItem(
                verificarBlocos ? Material.DIAMOND_PICKAXE : Material.STONE_PICKAXE,
                verificarBlocos ? ChatColor.GREEN + "Contar Blocos: SIM" : ChatColor.RED + "Contar Blocos: NÃO (Recomendado Bedrock)",
                Arrays.asList(ChatColor.GRAY + "Deixe em NÃO para evitar kick", ChatColor.GRAY + "no Bedrock ao minerar blocos.")
        ));

        player.openInventory(inv);
    }

    private ItemStack criarItem(Material material, String nome, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(nome);
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    @EventHandler
    public void aoClicarMenu(InventoryClickEvent event) {
        if (!event.getView().getTitle().equals(TITULO_MENU)) return;
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player)) return;
        Player player = (Player) event.getWhoClicked();
        int slot = event.getRawSlot();

        if (slot == 10) {
            ativado = !ativado;
        } else if (slot == 12) {
            if (limiteCps > 5) limiteCps--;
        } else if (slot == 14) {
            if (limiteCps < 100) limiteCps++;
        } else if (slot == 16) {
            punirKick = !punirKick;
        } else if (slot == 22) {
            verificarBlocos = !verificarBlocos;
        } else {
            return;
        }

        salvarConfig();
        abrirMenu(player);
    }

    private boolean atingiuLimite(Player player) {
        if (!ativado) return false;
        if (player.hasPermission("limitecps.bypass")) return false;

        UUID uuid = player.getUniqueId();
        long agora = System.currentTimeMillis();

        cliques.putIfAbsent(uuid, new ArrayList<>());
        List<Long> lista = cliques.get(uuid);

        lista.removeIf(tempo -> (agora - tempo) > 1000);
        lista.add(agora);

        if (lista.size() > limiteCps) {
            if (punirKick) {
                cliques.remove(uuid);
                player.kickPlayer(ChatColor.RED + "Você foi expulso!\n" + ChatColor.GRAY + "Motivo: Limite de " + limiteCps + " CPS ultrapassado.");
            } else {
                if (!ultimoAviso.containsKey(uuid) || (agora - ultimoAviso.get(uuid)) > 2000) {
                    player.sendMessage(ChatColor.RED + "Limite de " + limiteCps + " CPS atingido! Reduza os cliques.");
                    ultimoAviso.put(uuid, agora);
                }
            }
            return true;
        }
        return false;
    }

    @EventHandler
    public void aoClicar(PlayerInteractEvent event) {
        if (event.getAction() == Action.LEFT_CLICK_AIR || (verificarBlocos && event.getAction() == Action.LEFT_CLICK_BLOCK)) {
            if (atingiuLimite(event.getPlayer())) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void aoBater(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player) {
            Player player = (Player) event.getDamager();
            if (atingiuLimite(player)) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void aoSair(PlayerQuitEvent event) {
        cliques.remove(event.getPlayer().getUniqueId());
        ultimoAviso.remove(event.getPlayer().getUniqueId());
    }
}

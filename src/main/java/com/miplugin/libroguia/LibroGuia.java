package com.miplugin.libroguia;

import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;

/**
 * LibroGuia: un libro in-game con la guía de los plugins del servidor.
 * Cada sección del libro sale de config.yml -> secciones.
 */
public final class LibroGuia extends JavaPlugin implements Listener, TabExecutor {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();
    private static final int ENTRADAS_POR_PAGINA = 7;

    private List<Component> paginas = List.of();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        construirLibro();

        PluginCommand cmd = getCommand("guia");
        if (cmd != null) {
            cmd.setExecutor(this);
            cmd.setTabCompleter(this);
        }
        getServer().getPluginManager().registerEvents(this, this);
    }

    // ------------------------------------------------------------------
    // Construcción del libro
    // ------------------------------------------------------------------

    private void construirLibro() {
        ConfigurationSection secciones = getConfig().getConfigurationSection("secciones");
        List<String> ids = new ArrayList<>();
        if (secciones != null) {
            ids.addAll(secciones.getKeys(false));
        }

        // Cuántas páginas ocupa el índice (se pagina si hay muchas secciones)
        int paginasIndice = Math.max(1, (ids.size() + ENTRADAS_POR_PAGINA - 1) / ENTRADAS_POR_PAGINA);

        // Página (1-based) donde empieza cada sección
        List<List<String>> contenidos = new ArrayList<>();
        int[] inicio = new int[ids.size()];
        int siguiente = paginasIndice + 1;
        for (int i = 0; i < ids.size(); i++) {
            List<String> paginasSeccion = secciones.getStringList(ids.get(i) + ".paginas");
            if (paginasSeccion.isEmpty()) {
                paginasSeccion = List.of("&7(Esta sección aún no tiene contenido)");
            }
            contenidos.add(paginasSeccion);
            inicio[i] = siguiente;
            siguiente += paginasSeccion.size();
        }

        List<Component> resultado = new ArrayList<>();

        // Páginas del índice
        String tituloLibro = getConfig().getString("titulo-libro", "&0&lGuía del Servidor");
        for (int p = 0; p < paginasIndice; p++) {
            Component pagina = Component.empty();
            if (p == 0) {
                pagina = pagina
                        .append(LEGACY.deserialize(tituloLibro))
                        .append(Component.newline())
                        .append(LEGACY.deserialize("&8Toca una sección:"))
                        .append(Component.newline());
            }
            int desde = p * ENTRADAS_POR_PAGINA;
            int hasta = Math.min(desde + ENTRADAS_POR_PAGINA, ids.size());
            for (int i = desde; i < hasta; i++) {
                String titulo = secciones.getString(ids.get(i) + ".titulo", ids.get(i));
                Component entrada = LEGACY.deserialize("&1» " + titulo)
                        .clickEvent(ClickEvent.changePage(inicio[i]))
                        .hoverEvent(HoverEvent.showText(Component.text("Ir a la sección", NamedTextColor.GRAY)));
                pagina = pagina.append(Component.newline()).append(entrada);
            }
            resultado.add(pagina);
        }

        // Páginas de contenido, cada una con un enlace para volver al índice
        Component volver = Component.newline().append(
                Component.text("« Índice", NamedTextColor.DARK_BLUE)
                        .clickEvent(ClickEvent.changePage(1))
                        .hoverEvent(HoverEvent.showText(Component.text("Volver al índice", NamedTextColor.GRAY))));
        for (List<String> paginasSeccion : contenidos) {
            for (String texto : paginasSeccion) {
                resultado.add(LEGACY.deserialize("&0" + texto).append(volver));
            }
        }

        this.paginas = List.copyOf(resultado);
    }

    private Component autor() {
        return LEGACY.deserialize(getConfig().getString("autor", "Servidor"));
    }

    private Book crearLibro() {
        return Book.book(Component.text("Guía del Servidor"), autor(), paginas);
    }

    private ItemStack crearItem() {
        ItemStack item = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta meta = (BookMeta) item.getItemMeta();
        meta.title(Component.text("Guía del Servidor"));
        meta.author(autor());
        meta.addPages(paginas.toArray(new Component[0]));
        item.setItemMeta(meta);
        return item;
    }

    private void entregarLibro(Player jugador) {
        jugador.getInventory().addItem(crearItem()).values()
                .forEach(sobrante -> jugador.getWorld().dropItemNaturally(jugador.getLocation(), sobrante));
    }

    // ------------------------------------------------------------------
    // Comandos
    // ------------------------------------------------------------------

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("libroguia.admin")) {
                sender.sendMessage(Component.text("No tienes permiso para hacer eso.", NamedTextColor.RED));
                return true;
            }
            reloadConfig();
            construirLibro();
            sender.sendMessage(Component.text("Guía recargada.", NamedTextColor.GREEN));
            return true;
        }

        if (!(sender instanceof Player jugador)) {
            sender.sendMessage("Este comando solo lo pueden usar jugadores.");
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("libro")) {
            entregarLibro(jugador);
            jugador.sendMessage(Component.text("Recibiste una copia de la guía.", NamedTextColor.GREEN));
            return true;
        }

        jugador.openBook(crearLibro());
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> opciones = new ArrayList<>();
            opciones.add("libro");
            if (sender.hasPermission("libroguia.admin")) {
                opciones.add("reload");
            }
            String escrito = args[0].toLowerCase();
            return opciones.stream().filter(o -> o.startsWith(escrito)).toList();
        }
        return List.of();
    }

    // ------------------------------------------------------------------
    // Eventos
    // ------------------------------------------------------------------

    @EventHandler
    public void alEntrar(PlayerJoinEvent evento) {
        Player jugador = evento.getPlayer();
        if (getConfig().getBoolean("dar-libro-primera-vez", true) && !jugador.hasPlayedBefore()) {
            entregarLibro(jugador);
        }
    }
}

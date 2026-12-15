package com.apso.macro.ui.desktop;

import java.awt.AWTException;
import java.awt.CheckboxMenuItem;
import java.awt.Menu;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.logging.Logger;

/**
 * Ícone perto do relógio: na cor do perfil ativo, com o nome no tooltip. O menu abre o app,
 * troca de perfil, pausa as macros e fecha o app. Toda chamada daqui roda na thread do AWT;
 * quem recebe os callbacks deve passar para a thread do JavaFX.
 */
public final class TrayController {

    private static final Logger LOG = Logger.getLogger(TrayController.class.getName());

    /** Perfil para o menu. */
    public record Item(String id, String name, String color, boolean active) {
    }

    /** Textos já traduzidos. */
    public record Texts(String open, String profiles, String pause, String exit, String tooltip) {
    }

    public interface Callbacks {
        void open();

        void switchProfile(String id);

        void setPaused(boolean paused);

        void exit();
    }

    private final Callbacks callbacks;
    private TrayIcon icon;

    public TrayController(Callbacks callbacks) {
        this.callbacks = callbacks;
    }

    public static boolean isSupported() {
        try {
            return SystemTray.isSupported();
        } catch (RuntimeException | Error e) {
            return false;
        }
    }

    /** Mostra ou atualiza o ícone. Pode ser chamado de qualquer thread. */
    public void update(List<Item> profiles, boolean paused, Texts t) {
        java.awt.EventQueue.invokeLater(() -> updateNow(profiles, paused, t));
    }

    private void updateNow(List<Item> profiles, boolean paused, Texts t) {
        if (!isSupported()) {
            return;
        }
        Item active = profiles.stream().filter(Item::active).findFirst().orElse(null);
        String color = active == null ? "#2ECC71" : active.color();
        String name = active == null ? "APSO Macro" : active.name();
        SystemTray tray = SystemTray.getSystemTray();
        int size = Math.max(16, tray.getTrayIconSize().width);
        java.awt.Image img = TrayIcons.icon(size * 2, color, name, paused)
                .getScaledInstance(size, size, java.awt.Image.SCALE_SMOOTH);
        String tip = t.tooltip() + name + (paused ? "  (" + t.pause() + ")" : "");
        if (tip.length() > 120) {
            tip = tip.substring(0, 120);
        }

        PopupMenu menu = new PopupMenu();
        MenuItem open = new MenuItem(t.open());
        open.addActionListener(e -> callbacks.open());
        menu.add(open);
        menu.addSeparator();
        Menu sub = new Menu(t.profiles());
        for (Item p : profiles) {
            CheckboxMenuItem mi = new CheckboxMenuItem(p.name(), p.active());
            mi.addItemListener(e -> {
                if (!p.active()) {
                    callbacks.switchProfile(p.id());
                } else {
                    mi.setState(true);
                }
            });
            sub.add(mi);
        }
        menu.add(sub);
        CheckboxMenuItem pause = new CheckboxMenuItem(t.pause(), paused);
        pause.addItemListener(e -> callbacks.setPaused(pause.getState()));
        menu.add(pause);
        menu.addSeparator();
        MenuItem exit = new MenuItem(t.exit());
        exit.addActionListener(e -> callbacks.exit());
        menu.add(exit);

        if (icon == null) {
            icon = new TrayIcon(img, tip, menu);
            icon.setImageAutoSize(false);
            icon.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (e.getButton() == MouseEvent.BUTTON1 && e.getClickCount() >= 2) {
                        callbacks.open();
                    }
                }
            });
            try {
                tray.add(icon);
            } catch (AWTException e) {
                LOG.warning("Ícone perto do relógio indisponível: " + e.getMessage());
                icon = null;
            }
        } else {
            icon.setImage(img);
            icon.setToolTip(tip);
            icon.setPopupMenu(menu);
        }
    }

    /** Balão do Windows (uma vez, para avisar que o app continua rodando). */
    public void notify(String title, String text) {
        java.awt.EventQueue.invokeLater(() -> {
            if (icon != null) {
                icon.displayMessage(title, text, TrayIcon.MessageType.INFO);
            }
        });
    }

    public void remove() {
        Runnable r = () -> {
            if (icon != null) {
                SystemTray.getSystemTray().remove(icon);
                icon = null;
            }
        };
        if (java.awt.EventQueue.isDispatchThread()) {
            r.run();
        } else {
            try {
                java.awt.EventQueue.invokeAndWait(r);
            } catch (Exception e) {
                // fechando
            }
        }
    }
}

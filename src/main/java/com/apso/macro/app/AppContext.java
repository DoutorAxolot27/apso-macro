package com.apso.macro.app;

import com.apso.macro.action.ActionDispatcher;
import com.apso.macro.action.ActionRegistry;
import com.apso.macro.action.MediaExecutor;
import com.apso.macro.action.OpenAppExecutor;
import com.apso.macro.action.OpenTargetExecutor;
import com.apso.macro.action.SwitchProfileExecutor;
import com.apso.macro.device.mock.VirtualMacroPad;
import com.apso.macro.input.InputRouter;
import com.apso.macro.persistence.AppPaths;
import com.apso.macro.persistence.AppSettings;
import com.apso.macro.persistence.JsonProfileRepository;
import com.apso.macro.persistence.SettingsStore;
import com.apso.macro.platform.PlatformAdapter;
import com.apso.macro.profile.ProfileManager;
import com.apso.macro.ui.I18n;

import com.apso.macro.device.hid.KnownDevices;
import com.apso.macro.device.windows.RawInputMonitor;
import com.apso.macro.platform.OsInfo;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.logging.Logger;

/** Monta e guarda as peças do aplicativo. Nada aqui depende da interface. */
public final class AppContext implements AutoCloseable {

    private static final Logger LOG = Logger.getLogger(AppContext.class.getName());
    public static final String VERSION = "0.3.0";

    public final AppPaths paths;
    public final PlatformAdapter platform;
    public final SettingsStore settingsStore;
    public final AppSettings settings;
    public final ProfileManager profiles;
    public final ActionRegistry registry;
    public final ActionDispatcher dispatcher;
    public final VirtualMacroPad virtualPad;
    public final InputRouter router;
    /** Leitura do MacroPad real (só Windows; null nos outros sistemas). Ligada ao abrir o app. */
    public final RawInputMonitor rawMonitor;
    /** MacroPad real ligado às ações pelo mapa aprendido (B3, Modo 2). */
    public final com.apso.macro.device.windows.RealPadSource realPad = new com.apso.macro.device.windows.RealPadSource();
    public final com.apso.macro.persistence.MappingStore mappingStore;
    private volatile com.apso.macro.device.hid.LearnedMapping mapping;
    private final java.util.concurrent.ScheduledExecutorService watcher;
    private volatile boolean realConnected;
    private final List<Consumer<RawInputMonitor.RawEvent>> rawListeners = new CopyOnWriteArrayList<>();

    private AppContext(AppPaths paths, PlatformAdapter platform) throws IOException {
        this.paths = paths;
        this.platform = platform;
        this.settingsStore = new SettingsStore(paths.settingsFile());
        this.settings = settingsStore.load();

        this.profiles = new ProfileManager(new JsonProfileRepository(paths));
        this.registry = new ActionRegistry()
                .register(new OpenAppExecutor())
                .register(new OpenTargetExecutor(platform))
                .register(new MediaExecutor(platform))
                .register(new com.apso.macro.action.ShortcutExecutor(platform))
                .register(new com.apso.macro.action.ScrollExecutor(platform))
                .register(new SwitchProfileExecutor(profiles::activate))
                .register(new com.apso.macro.action.TypeTextExecutor(platform))
                .register(new com.apso.macro.action.DisplayExecutor(platform));
        registry.register(new com.apso.macro.action.SequenceExecutor(registry));
        this.dispatcher = new ActionDispatcher(registry);

        String defaultName = new I18n(settings.language).t("profile.defaultName");
        profiles.load(settings.activeProfileId, defaultName);
        profiles.addListener(new ProfileManager.Listener() {
            @Override
            public void activeChanged(com.apso.macro.profile.Profile active) {
                settings.activeProfileId = active.id();
                saveSettings();
            }
        });
        settings.activeProfileId = profiles.active().id();

        this.virtualPad = new VirtualMacroPad();
        this.router = new InputRouter(profiles, dispatcher);
        virtualPad.addInputListener(router);
        virtualPad.addDeviceListener(new com.apso.macro.device.DeviceProvider.DeviceListener() {
            @Override
            public void connected(com.apso.macro.device.DeviceDescriptor device) {
                LOG.info("Dispositivo conectado: " + device.name());
            }

            @Override
            public void disconnected(com.apso.macro.device.DeviceDescriptor device) {
                router.deviceDisconnected(device.id());
                LOG.info("Dispositivo desconectado: " + device.name());
            }
        });
        virtualPad.start();

        this.rawMonitor = OsInfo.isWindows()
                ? new RawInputMonitor(KnownDevices::isMini6, e -> rawListeners.forEach(l -> l.accept(e)))
                : null;

        this.mappingStore = new com.apso.macro.persistence.MappingStore(paths);
        this.mapping = mappingStore.load();
        realPad.setMapping(mapping);
        realPad.addInputListener(router);
        realPad.start();
        rawListeners.add(realPad);

        if (rawMonitor != null) {
            // Leitura ligada desde o início: só eventos deste MacroPad passam do filtro.
            try {
                rawMonitor.start();
            } catch (IOException e) {
                LOG.warning("Leitura do MacroPad não iniciou: " + e.getMessage());
            }
            realConnected = !macroPadInterfaces().isEmpty();
            watcher = java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "apso-macro-device-watch");
                t.setDaemon(true);
                return t;
            });
            watcher.scheduleWithFixedDelay(this::checkConnection, 3, 3, java.util.concurrent.TimeUnit.SECONDS);
        } else {
            watcher = null;
        }
    }

    private void checkConnection() {
        boolean now = !macroPadInterfaces().isEmpty();
        if (now != realConnected) {
            realConnected = now;
            if (!now) {
                router.deviceDisconnected(com.apso.macro.device.windows.RealPadSource.DEVICE_ID);
            }
            LOG.info(now ? "MacroPad conectado" : "MacroPad desconectado");
        }
    }

    /** Se o MacroPad real está conectado (última checagem, a cada 3 s). */
    public boolean realPadConnected() {
        return realConnected;
    }

    /** Mapa aprendido no Teste guiado, ou null. */
    public com.apso.macro.device.hid.LearnedMapping mapping() {
        return mapping;
    }

    /** Salva e passa a usar o mapa aprendido. */
    public void useMapping(com.apso.macro.device.hid.LearnedMapping m) throws IOException {
        mappingStore.save(m);
        mapping = m;
        realPad.setMapping(m);
        LOG.info("Mapa do MacroPad salvo: " + realPad.activeControls() + " controles ligados às ações");
    }

    public void addRawListener(Consumer<RawInputMonitor.RawEvent> l) {
        rawListeners.add(l);
    }

    /** Interfaces do MacroPad conectadas agora (vazio se não houver ou fora do Windows). */
    public List<RawInputMonitor.InterfaceInfo> macroPadInterfaces() {
        if (!OsInfo.isWindows()) {
            return List.of();
        }
        try {
            return RawInputMonitor.listInterfaces(KnownDevices::isMini6);
        } catch (RuntimeException | Error e) {
            LOG.warning("Não foi possível listar interfaces HID: " + e);
            return List.of();
        }
    }

    /**
     * @param homeOverride pasta de dados alternativa (--home), ou null para a padrão
     */
    public static AppContext create(Path homeOverride) throws IOException {
        PlatformAdapter platform = PlatformAdapter.detect();
        AppPaths paths = new AppPaths(homeOverride != null ? homeOverride : platform.defaultDataDir())
                .ensureDirectories();
        AppLogging.init(paths.logsDir());
        LOG.info("APSO Macro " + VERSION + " iniciando em " + platform.name() + ", dados: " + paths.root());
        return new AppContext(paths, platform);
    }

    public synchronized void saveSettings() {
        try {
            settingsStore.save(settings);
        } catch (IOException e) {
            LOG.warning("Não foi possível salvar settings.json: " + e.getMessage());
        }
    }

    @Override
    public void close() {
        if (watcher != null) {
            watcher.shutdownNow();
        }
        realPad.close();
        if (rawMonitor != null) {
            rawMonitor.close();
        }
        virtualPad.close();
        dispatcher.close();
        saveSettings();
        LOG.info("APSO Macro encerrado");
    }
}

package com.apso.macro.persistence;

/**
 * Configurações gerais. Guarda também como a janela foi deixada (tamanho, tela aberta).
 * Campos públicos simples para o Gson; valores fora do esperado são corrigidos em {@link #sanitize()}.
 */
public final class AppSettings {

    public static final int SCHEMA_VERSION = 1;

    public int schemaVersion = SCHEMA_VERSION;
    /** "pt-BR" ou "en-US". */
    public String language = "pt-BR";
    /** "dark" ou "light". */
    public String theme = "dark";
    public String activeProfileId = "default";
    public double windowWidth = 1180;
    public double windowHeight = 760;
    public boolean maximized = false;
    /** Última tela aberta: DEVICES, PROFILES, ACTIONS, SETTINGS, DIAGNOSTICS. */
    public String lastView = "ACTIONS";
    /** Último controle selecionado no editor. */
    public String lastControl = "K1";
    /** Fechar a janela deixa o app rodando perto do relógio (as macros continuam). */
    public boolean closeToTray = true;
    /** Mostra um aviso rápido com a cor e o nome do perfil ao trocar de perfil. */
    public boolean profileToast = true;
    /** Já mostrou o aviso "continua rodando perto do relógio". */
    public boolean trayHintShown = false;

    public AppSettings sanitize() {
        if (!"pt-BR".equals(language) && !"en-US".equals(language)) {
            language = "pt-BR";
        }
        if (!"dark".equals(theme) && !"light".equals(theme)) {
            theme = "dark";
        }
        if (Double.isNaN(windowWidth) || windowWidth < 900 || windowWidth > 10000) {
            windowWidth = 1180;
        }
        if (Double.isNaN(windowHeight) || windowHeight < 600 || windowHeight > 10000) {
            windowHeight = 760;
        }
        if (lastView == null) {
            lastView = "ACTIONS";
        }
        if (lastControl == null) {
            lastControl = "K1";
        }
        schemaVersion = SCHEMA_VERSION;
        return this;
    }
}

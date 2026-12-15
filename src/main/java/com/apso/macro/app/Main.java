package com.apso.macro.app;

import javafx.application.Application;

/**
 * Ponto de entrada. Argumentos:
 * <ul>
 *   <li>{@code --home <pasta>}: usa outra pasta de dados (para testes, ex.: C:\ApsoDev\macro).</li>
 *   <li>{@code --snapshot <pasta>}: (desenvolvimento) salva PNGs das telas e fecha.</li>
 * </ul>
 * Esta classe não estende Application de propósito: assim o JavaFX inicia corretamente
 * também a partir do classpath.
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        if (java.util.Arrays.asList(args).contains("--hid-list")) {
            listHid();
            return;
        }
        var listen = MacroApp.argValue(java.util.Arrays.asList(args), "--hid-listen");
        if (listen.isPresent()) {
            listenHid(Integer.parseInt(listen.get()));
            return;
        }
        Application.launch(MacroApp.class, args);
    }

    /** --hid-listen N: lê o MacroPad por N segundos (somente leitura) e imprime os eventos. */
    private static void listenHid(int seconds) {
        var monitor = new com.apso.macro.device.windows.RawInputMonitor(
                com.apso.macro.device.hid.KnownDevices::isMini6,
                e -> System.out.println(com.apso.macro.ui.MainView.formatRawPublic(e)));
        try {
            monitor.start();
            System.out.println("Lendo por " + seconds + " s. Aperte as teclas do MacroPad.");
            Thread.sleep(seconds * 1000L);
        } catch (Exception e) {
            System.out.println("Falhou: " + e.getMessage());
        } finally {
            System.out.println("Contagem: " + monitor.stats());
            monitor.stop();
            System.out.println("Leitura encerrada.");
        }
    }

    /** --hid-list: mostra as interfaces do MacroPad Mini 6-key vistas pelo Raw Input e sai. */
    private static void listHid() {
        if (!com.apso.macro.platform.OsInfo.isWindows()) {
            System.out.println("--hid-list só funciona no Windows.");
            return;
        }
        var list = com.apso.macro.device.windows.RawInputMonitor.listInterfaces(
                com.apso.macro.device.hid.KnownDevices::isMini6);
        if (list.isEmpty()) {
            System.out.println("MacroPad VID_1189&PID_8890 não encontrado. Está conectado?");
            return;
        }
        System.out.println("MacroPad " + list.get(0).path().usbId() + ": " + list.size() + " interfaces");
        for (var i : list) {
            System.out.printf("  %-14s page 0x%04X usage 0x%04X  %s%n", i.path().interfaceLabel(),
                    i.usagePage(), i.usage(), com.apso.macro.device.hid.HidNames.usage(i.usagePage(), i.usage()));
        }
    }
}

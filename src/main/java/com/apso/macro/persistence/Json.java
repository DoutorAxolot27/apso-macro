package com.apso.macro.persistence;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

/** Configuração única do Gson: JSON legível e sem escapar caracteres como &amp; em URLs. */
public final class Json {

    public static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create();

    private Json() {
    }
}

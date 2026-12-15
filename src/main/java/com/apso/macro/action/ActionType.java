package com.apso.macro.action;

/** Tipos de ação do MVP (D1). Os nomes são gravados no JSON: não renomear sem migração. */
public enum ActionType {
    NONE(Group.GENERAL),
    OPEN_APP(Group.OPEN),
    OPEN_PATH(Group.OPEN),
    OPEN_URL(Group.OPEN),
    VOLUME_UP(Group.MEDIA),
    VOLUME_DOWN(Group.MEDIA),
    MUTE_TOGGLE(Group.MEDIA),
    MEDIA_PLAY_PAUSE(Group.MEDIA),
    MEDIA_NEXT(Group.MEDIA),
    MEDIA_PREVIOUS(Group.MEDIA),
    SEND_SHORTCUT(Group.GENERAL),
    SCROLL_UP(Group.GENERAL),
    SCROLL_DOWN(Group.GENERAL),
    SWITCH_PROFILE(Group.GENERAL),
    TYPE_TEXT(Group.GENERAL),
    SEQUENCE(Group.GENERAL),
    DISPLAY_RESOLUTION(Group.GENERAL),
    /** Só existe como passo de uma sequência. */
    WAIT(Group.GENERAL);

    public enum Group { GENERAL, OPEN, MEDIA }

    private final Group group;

    ActionType(Group group) {
        this.group = group;
    }

    public Group group() {
        return group;
    }

    public boolean isMedia() {
        return group == Group.MEDIA;
    }

    /** Pode ser escolhido direto num controle (WAIT só dentro de sequência). */
    public boolean selectable() {
        return this != WAIT;
    }

    /** Pode ser um passo de sequência: sem sequência dentro de sequência e sem trocar perfil no meio. */
    public boolean allowedInSequence() {
        return this != NONE && this != SEQUENCE && this != SWITCH_PROFILE;
    }

    public boolean usesPath() {
        return this == OPEN_APP || this == OPEN_PATH;
    }

    /** Chave de tradução do nome da ação. */
    public String i18nKey() {
        return "action." + name();
    }
}

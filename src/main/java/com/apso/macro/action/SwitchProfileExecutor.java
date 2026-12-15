package com.apso.macro.action;

import java.util.Optional;
import java.util.Set;

/**
 * Troca o perfil ativo. Só muda qual perfil está ativo: nunca executa ações do perfil de
 * destino, então não há como criar recursão entre perfis.
 */
public final class SwitchProfileExecutor implements ActionExecutor {

    /** Ativa o perfil e devolve o nome dele, ou vazio se não existir. */
    @FunctionalInterface
    public interface ProfileSwitcher {
        Optional<String> activate(String profileId);
    }

    private final ProfileSwitcher switcher;

    public SwitchProfileExecutor(ProfileSwitcher switcher) {
        this.switcher = switcher;
    }

    @Override
    public Set<ActionType> types() {
        return Set.of(ActionType.SWITCH_PROFILE);
    }

    @Override
    public ActionResult execute(Binding binding) {
        return switcher.activate(binding.target())
                .map(name -> ActionResult.ok("result.profile.switched", name))
                .orElseGet(() -> ActionResult.failed("result.profile.notFound", binding.target()));
    }
}

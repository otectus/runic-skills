package com.otectus.runicskills.kubejs;

import com.otectus.runicskills.client.core.ValueType;
import com.otectus.runicskills.kubejs.events.CustomEvents;
import com.otectus.runicskills.registry.skill.Skill;
import dev.latvian.mods.kubejs.event.EventGroupRegistry;
import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingRegistry;

/**
 * Runic Skills' KubeJS plugin, listed in {@code kubejs.plugins.txt}.
 *
 * <p>KubeJS 2101 (NeoForge 1.21.1) made a plugin an interface whose events are registered into an
 * {@link EventGroupRegistry} and whose bindings go into a {@link BindingRegistry}; the group, the event
 * names and the binding names are the ones the Forge line's scripts already use.
 */
public class Plugin implements KubeJSPlugin {

    @Override
    public void registerBindings(BindingRegistry bindings) {
        bindings.add("ValueType", ValueType.class);
        bindings.add("Skill", Skill.class);
    }

    @Override
    public void registerEvents(EventGroupRegistry registry) {
        registry.register(CustomEvents.GROUP);
    }
}

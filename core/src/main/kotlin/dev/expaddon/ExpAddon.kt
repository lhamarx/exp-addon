package dev.expaddon

import org.blackaddons.api.Addon
import org.blackaddons.api.AddonContext
import org.blackaddons.api.feature.FeatureCategory
import org.blackaddons.api.ui.icon.LucideIcons

/** The ClickGUI tab for this addon. A feature joins it by living in `...features.impl.experiments`. */
object ExpCategory : FeatureCategory("experiments", LucideIcons.skills, label = "Auto Experiments")

/** The entrypoint `fabric.mod.json` names. Every `Feature` object in this package and below is found on its own. */
object ExpAddon : Addon {
    override val id: String = "exp-addon"

    override val categories: List<FeatureCategory> = listOf(ExpCategory)

    override fun onLoad(context: AddonContext) {
        log.info("Loaded - Exp Addon by lhamarx")
    }
}

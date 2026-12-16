package dev.expaddon

import org.blackaddons.api.Addon
import org.blackaddons.api.AddonContext
import org.blackaddons.api.feature.FeatureCategory
import org.blackaddons.api.ui.icon.LucideIcons

object ExpCategory : FeatureCategory("experiments", LucideIcons.skills, label = "Auto Experiments")

object ExpAddon : Addon {
    override val id: String = "exp-addon"

    override val categories: List<FeatureCategory> = listOf(ExpCategory)

    override fun onLoad(context: AddonContext) {
        log.info("Loaded - Exp Addon by lhamarx")
    }
}

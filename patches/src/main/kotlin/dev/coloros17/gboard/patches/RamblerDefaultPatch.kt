package dev.coloros17.gboard.patches

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import dev.jason.gboardpatches.patches.gboard.features.rambler.gboardRamblerOfficialSelectorPatch
import dev.jason.gboardpatches.patches.gboard.shared.GboardMethodTarget
import dev.jason.gboardpatches.patches.gboard.shared.addHelperMethodIfMissing
import dev.jason.gboardpatches.patches.gboard.shared.mutableClass

private const val SELECTION = "Lndi;"
private const val STOCK_READ = "morpheRamblerStocka"
private const val SELECT_BY_DEFAULT = "coloros17SelectRamblerByDefault"

/**
 * Selects Rambler on a fresh install. Gboard's voice setting has no stored value until the user
 * opens the voice page, and GboardWu leaves it on Standard, which has no light bar. This is the
 * same "nothing stored yet" rule Gboard uses itself, so a later choice of Standard is kept, and
 * Google's notice about how Rambler processes audio still appears on first use.
 */
internal val ramblerDefaultPatch = bytecodePatch(
    description = "Selects Rambler until the user picks a dictation type.",
) {
    compatibleWith(Constants.COMPATIBILITY_GBOARD)
    dependsOn(gboardRamblerOfficialSelectorPatch)

    execute {
        val stockRead = GboardMethodTarget(SELECTION, STOCK_READ, listOf("Landroid/content/Context;"), "Z")
            .resolve(this)
        val preference = stockRead.instructions
            .filter { it.opcode == Opcode.CONST }
            .map { (it as NarrowLiteralInstruction).narrowLiteral }
            .single()
        GboardMethodTarget("Lqzm;", "ak", listOf("I"), "Z").resolve(this)
        GboardMethodTarget("Lcgm;", "q", listOf("I", "Z"), "V").resolve(this)

        mutableClass(SELECTION).addHelperMethodIfMissing(
            SELECT_BY_DEFAULT,
            listOf("Landroid/content/Context;"),
            "V",
            AccessFlags.PRIVATE.value or AccessFlags.STATIC.value,
            4,
            """
                :start
                invoke-static {p0}, Lqzm;->I(Landroid/content/Context;)Lqzm;
                move-result-object v0
                const v1, $preference
                invoke-virtual {v0, v1}, Lqzm;->ak(I)Z
                move-result v2
                if-nez v2, :end
                const/4 v2, 0x1
                invoke-virtual {v0, v1, v2}, Lcgm;->q(IZ)V
                :end
                return-void
                .catch Ljava/lang/Throwable; {:start .. :end} :failed
                :failed
                move-exception v0
                return-void
            """.trimIndent(),
        )
        GboardMethodTarget(SELECTION, "a", listOf("Landroid/content/Context;"), "Z").resolve(this)
            .addInstructions(0, "invoke-static {p0}, $SELECTION->$SELECT_BY_DEFAULT(Landroid/content/Context;)V")
    }
}

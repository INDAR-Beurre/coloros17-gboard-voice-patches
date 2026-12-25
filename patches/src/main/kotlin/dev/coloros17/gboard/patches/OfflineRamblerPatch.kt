package dev.coloros17.gboard.patches

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import com.android.tools.smali.dexlib2.AccessFlags
import dev.jason.gboardpatches.patches.gboard.shared.GboardMethodTarget
import dev.jason.gboardpatches.patches.gboard.shared.addHelperMethodIfMissing
import dev.jason.gboardpatches.patches.gboard.shared.mutableClass

private const val LOCAL = "Ldev/coloros17/gboard/extension/offline/OfflineRambler;"
private const val HOST = "Ldev/coloros17/gboard/extension/offline/RamblerHost;"
private const val CONTEXT = "Landroid/content/Context;"
private const val OBJECT = "Ljava/lang/Object;"
private const val FACTORY = "Lkqu;"
private const val RESOLVER = "Lfjw;"

private val offlineLibraries = resourcePatch(description = "Install the ARM64 speech runtime.") {
    finalize {
        val loader = object {}.javaClass.classLoader
        for (cpu in listOf("v80", "v82")) {
            val library = "libcoloros17_offline_$cpu.so"
            val target = this["lib/arm64-v8a/$library", false]
            target.parentFile?.mkdirs()
            checkNotNull(loader.getResourceAsStream("offline-rambler/$library")) {
                "Missing $library. Run native/offline-rambler/build.sh before bundling."
            }.use { input -> target.outputStream().use { input.copyTo(it) } }
        }
    }
}

/** Keep Gboard's Rambler session, UI, microphone, stop/cancel and surrounding-text handling.
 * Only the local recognizer's PCM-to-text step changes. All bindings target 18.8.3 arm64.
 */
internal val offlineRamblerPatch = bytecodePatch(description = "Run Rambler locally with a downloaded speech pack.") {
    dependsOn(colorOs17UiPatch, offlineLibraries)
    execute {
        val params = listOf(CONTEXT, "Lktt;")
        // ktt.n is true for Rambler only. Leave Standard and other voice clients alone.
        GboardMethodTarget(FACTORY, "n", params, "Z").resolve(this).addInstructions(0, """
            iget-boolean v0, p1, Lktt;->n:Z
            if-eqz v0, :stock
            invoke-static {p0}, $LOCAL->useLocal($CONTEXT)Z
            move-result v0
            if-eqz v0, :stock
            const/4 v0, 0x0
            return v0
            :stock
            nop
        """.trimIndent())
        GboardMethodTarget(FACTORY, "m", params, "Z").resolve(this).addInstructions(0, """
            iget-boolean v0, p1, Lktt;->n:Z
            if-eqz v0, :stock
            invoke-static {p0}, $LOCAL->available($CONTEXT)Z
            move-result v0
            if-eqz v0, :stock
            return v0
            :stock
            nop
        """.trimIndent())
        // Registration of the built-in Lite module is device dependent. Construct the same
        // recognizer here so the factory and the actual start path make the same choice.
        GboardMethodTarget("Lfkk;", "<init>", listOf(CONTEXT, "Lsmi;"), "V").resolve(this)
        GboardMethodTarget(FACTORY, "b", listOf("Lktt;", "Lsmi;"), "Lkth;").resolve(this)
            .addInstructions(0, """
                iget-boolean v0, p1, Lktt;->n:Z
                if-eqz v0, :stock
                iget-object v0, p0, Lkqu;->e:Landroid/content/Context;
                invoke-static {v0}, $LOCAL->available($CONTEXT)Z
                move-result v1
                if-eqz v1, :stock
                new-instance v1, Lfkk;
                invoke-direct {v1, v0, p2}, Lfkk;-><init>(Landroid/content/Context;Lsmi;)V
                return-object v1
                :stock
                nop
            """.trimIndent())

        val resolver = mutableClass(RESOLVER)
        val public = AccessFlags.PUBLIC.value
        resolver.interfaces.add(HOST)
        GboardMethodTarget("Lfkd;", "h", listOf("Lpgo;", "Ljava/lang/String;"), "Ldir;").resolve(this)
        GboardMethodTarget("Lpgo;", "o", emptyList(), "Ljava/lang/CharSequence;").resolve(this)
        GboardMethodTarget("Lfkc;", "a", listOf("I"), "V").resolve(this)
        GboardMethodTarget("Lfkc;", "b", emptyList(), "V").resolve(this)
        resolver.addHelperMethodIfMissing("precedingText", emptyList(), "Ljava/lang/CharSequence;", public, 2, """
            iget-object v0, p0, Lfjw;->e:Lpgo;
            if-eqz v0, :empty
            invoke-virtual {v0}, Lpgo;->o()Ljava/lang/CharSequence;
            move-result-object v0
            return-object v0
            :empty
            const-string v0, ""
            return-object v0
        """)
        resolver.addHelperMethodIfMissing("onSpeechStarted", emptyList(), "V", public, 2, """
            iget-object v0, p0, Lfjw;->k:Lfkc;
            invoke-interface {v0}, Lfkc;->b()V
            return-void
        """)
        resolver.addHelperMethodIfMissing("onAudioLevel", listOf("I"), "V", public, 3, """
            iget-object v0, p0, Lfjw;->k:Lfkc;
            invoke-interface {v0, p1}, Lfkc;->a(I)V
            return-void
        """)
        resolver.addHelperMethodIfMissing("onCancelled", listOf(OBJECT, "Ljava/lang/Runnable;",
            "Ljava/util/concurrent/Executor;"), "V", public, 4, """
            check-cast p1, Lbdi;
            invoke-virtual {p1, p2, p3}, Lbdi;->a(Ljava/lang/Runnable;Ljava/util/concurrent/Executor;)V
            return-void
        """)
        resolver.addHelperMethodIfMissing("onTranscript", listOf(OBJECT, "Ljava/lang/String;"), "V", public, 4, """
            check-cast p1, Lbdi;
            iget-object v0, p0, Lfjw;->e:Lpgo;
            invoke-static {v0, p2}, Lfkd;->h(Lpgo;Ljava/lang/String;)Ldir;
            move-result-object v0
            invoke-virtual {p1, v0}, Lbdi;->b(Ljava/lang/Object;)Z
            return-void
        """)
        resolver.addHelperMethodIfMissing("onFailure", listOf(OBJECT, "Ljava/lang/Throwable;"), "V", public, 3, """
            check-cast p1, Lbdi;
            invoke-virtual {p1, p2}, Lbdi;->d(Ljava/lang/Throwable;)Z
            return-void
        """)
        GboardMethodTarget(RESOLVER, "a", listOf("Lbdi;"), OBJECT).resolve(resolver).addInstructions(0, """
            move-object/from16 v3, p0
            move-object/from16 v4, p1
            iget-object v0, v3, Lfjw;->j:Landroid/content/Context;
            iget-object v1, v3, Lfjw;->b:Ljava/io/InputStream;
            iget-object v2, v3, Lfjw;->c:Ljava/util/Locale;
            invoke-static {v0, v1, v2, v3, v4}, $LOCAL->begin(Landroid/content/Context;Ljava/io/InputStream;Ljava/util/Locale;$HOST$OBJECT)Z
            move-result v0
            if-eqz v0, :stock
            const-string v0, "Offline Rambler"
            return-object v0
            :stock
            nop
        """.trimIndent())
    }
}

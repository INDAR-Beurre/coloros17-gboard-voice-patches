import com.android.tools.r8.CompilationMode
import com.android.tools.r8.D8
import com.android.tools.r8.D8Command
import com.android.tools.r8.OutputMode
import com.android.tools.r8.utils.ArchiveResourceProvider
import java.io.File
import javax.inject.Inject
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.testing.Test
import org.gradle.jvm.tasks.Jar
import org.gradle.process.ExecOperations
import ru.vyarus.gradle.plugin.animalsniffer.AnimalSniffer

plugins {
    alias(libs.plugins.animalsniffer)
}

@CacheableTask
abstract class GenerateTargetBindingsTask @Inject constructor(
    private val execOperations: ExecOperations,
) : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val profileFile: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val productCatalogFile: RegularFileProperty

    @get:Optional
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val portBundleFile: RegularFileProperty

    @get:Classpath
    abstract val compilerClasspath: ConfigurableFileCollection

    @get:OutputFile
    abstract val bindingsOutputFile: RegularFileProperty

    @get:OutputFile
    abstract val admissionOutputFile: RegularFileProperty

    @TaskAction
    fun generate() {
        execOperations.javaexec {
            classpath(compilerClasspath)
            mainClass.set("dev.jason.gboardpatches.tools.bindings.TargetBindingGenerator")
            args(
                profileFile.get().asFile.absolutePath,
                productCatalogFile.get().asFile.absolutePath,
                portBundleFile.orNull?.asFile?.absolutePath ?: "-",
                bindingsOutputFile.get().asFile.absolutePath,
                admissionOutputFile.get().asFile.absolutePath,
            )
        }
    }
}

group = "dev.coloros17.gboard"

val generatedPatchInfoDir = layout.buildDirectory.dir("generated/sources/patchBuildInfo/kotlin/main")
val generatedVersionBindingsDir = layout.buildDirectory.dir("generated/sources/versionBindings/kotlin/main")
val generatedPreviewAssetsResourcesDir = layout.buildDirectory.dir("generated/resources/previewAssets/main")
val bindingCompilerSourceSet = sourceSets.create("bindingCompiler") {
    java.srcDir("src/bindingCompiler/kotlin")
}
val previewAssetsSourceDir = layout.projectDirectory.dir("src/main/resources/settings-previews")
val portBundleOverride = providers.gradleProperty("gboardPortBundleFile")
val versionBindingsOverride = providers.gradleProperty("gboardReviewedBindingsFile")
if (portBundleOverride.isPresent != versionBindingsOverride.isPresent) {
    throw GradleException(
        "gboardPortBundleFile and gboardReviewedBindingsFile must be provided together"
    )
}
val versionBindingsProfile = objects.fileProperty().apply {
    set(layout.projectDirectory.file("src/main/resources/gboard/gboard-version-bindings.json"))
    if (versionBindingsOverride.isPresent) {
        set(layout.file(versionBindingsOverride.map { path -> file(path) }))
    }
}
val gboardProductCatalog = layout.projectDirectory.file(
    "src/main/resources/gboard/gboard-port-product-catalog.json"
)
val syncExtensionTasks = listOf(
    project(":extensions:extension").tasks.named("syncExtension"),
    project(":extensions:calculator").tasks.named("syncExtension"),
)
val runtimeAbiOutputDirectories = syncExtensionTasks.map { task ->
    task.map { it.outputs.files.singleFile }
}
val compiledPatchClasses = layout.buildDirectory.dir("classes/kotlin/main")

sourceSets.test {
    compileClasspath += bindingCompilerSourceSet.output
    runtimeClasspath += bindingCompilerSourceSet.output
}

val generatePatchBuildInfo = tasks.register("generatePatchBuildInfo") {
    val outputDir = generatedPatchInfoDir
    val patchVersion = project.version.toString()

    inputs.property("patchVersion", patchVersion)
    outputs.dir(outputDir)

    doLast {
        val packageDir = outputDir.get().file("dev/jason/gboardpatches/patches/shared").asFile
        packageDir.mkdirs()

        packageDir.resolve("PatchBuildInfo.kt").writeText(
            """
            package dev.jason.gboardpatches.patches.shared

            internal object PatchBuildInfo {
                const val VERSION = "$patchVersion"
            }
            """.trimIndent()
        )
    }
}

val generatePreviewAssetsIndex = tasks.register("generatePreviewAssetsIndex") {
    val sourceDir = previewAssetsSourceDir
    val outputFile = generatedPreviewAssetsResourcesDir.map { directory ->
        directory.file("settings-previews/index.txt")
    }

    inputs.dir(sourceDir)
    outputs.file(outputFile)

    doLast {
        val sourceRoot = sourceDir.asFile
        if (!sourceRoot.exists()) {
            throw GradleException("Preview assets directory not found: $sourceRoot")
        }

        val indexedAssets = sourceRoot.walkTopDown()
            .filter { file -> file.isFile && file.name != "index.txt" }
            .map { file -> file.relativeTo(sourceRoot).invariantSeparatorsPath }
            .sorted()
            .toList()

        if (indexedAssets.isEmpty()) {
            throw GradleException("No preview assets found under $sourceRoot")
        }

        val output = outputFile.get().asFile
        output.parentFile.mkdirs()
        output.writeText(
            indexedAssets.joinToString(
                separator = System.lineSeparator(),
                postfix = System.lineSeparator()
            ),
            Charsets.UTF_8
        )
    }
}

val generateGboardVersionBindings = tasks.register<GenerateTargetBindingsTask>(
    "generateGboardVersionBindings"
) {
    val outputFile = generatedVersionBindingsDir.map { directory ->
        directory.file(
            "dev/jason/gboardpatches/patches/gboard/shared/generated/GboardVersionBindings.kt"
        )
    }
    val admissionOutputFile = generatedVersionBindingsDir.map { directory ->
        directory.file(
            "dev/jason/gboardpatches/patches/gboard/shared/generated/GboardTargetAdmission.kt"
        )
    }

    dependsOn(bindingCompilerSourceSet.classesTaskName)
    profileFile.set(versionBindingsProfile)
    productCatalogFile.set(gboardProductCatalog)
    if (portBundleOverride.isPresent) {
        portBundleFile.set(layout.file(portBundleOverride.map { path -> file(path) }))
    }
    compilerClasspath.from(bindingCompilerSourceSet.runtimeClasspath)
    bindingsOutputFile.set(outputFile)
    this.admissionOutputFile.set(admissionOutputFile)
}

patches {
    about {
        name = "ColorOS 17 Gboard Patches"
        description = "ColorOS 17 frosted glass, luminous contour glow, dynamic Monet Enter accent, and 120fps touch motion patches for Gboard."
        source = "https://github.com/INDAR-Beurre/coloros17-gboard-voice-patches"
        author = "lunar-os"
        contact = "na"
        website = "na"
        license = "GPLv3"
    }
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xcontext-parameters")
    }
}

sourceSets.named("main") {
    java.srcDir(generatedPatchInfoDir)
    java.srcDir(generatedVersionBindingsDir)
    resources.srcDir(generatedPreviewAssetsResourcesDir)
}

val patchListGeneratorClasspath = configurations.create("patchListGeneratorClasspath")

dependencies {
    patchListGeneratorClasspath(libs.gson)
    signature(libs.android.api.signature) { artifact { type = "signature" } }
    implementation(libs.gson)
    add(bindingCompilerSourceSet.implementationConfigurationName, libs.gson)
    testImplementation(libs.gson)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.ow2.asm:asm-analysis:9.7.1")
    testImplementation("org.ow2.asm:asm-tree:9.7.1")
}

animalsniffer {
    sourceSets = emptyList()
}

tasks {
    val verifyGboardCapabilityWiring = register<JavaExec>("verifyGboardCapabilityWiring") {
        description = "Fails packaging when admitted Gboard contributions are not wired."
        dependsOn("compileKotlin")
        classpath = sourceSets.main.get().runtimeClasspath
        mainClass.set(
            "dev.jason.gboardpatches.patches.gboard.registry.GboardCapabilityWiringVerifier"
        )
        args(gboardProductCatalog.asFile.absolutePath)
    }

    val mppJar = named<Jar>("jar") {
        dependsOn(verifyGboardCapabilityWiring)
    }

    named<Test>("test") {
        val builtMpp = mppJar.flatMap { task -> task.archiveFile }
        dependsOn(mppJar)
        dependsOn(syncExtensionTasks)
        inputs.file(builtMpp)
        runtimeAbiOutputDirectories.forEach { directory ->
            inputs.dir(directory).withPathSensitivity(PathSensitivity.RELATIVE)
        }
        inputs.dir(compiledPatchClasses)
            .withPathSensitivity(PathSensitivity.RELATIVE)
        doFirst {
            systemProperty("gboard.test.mpp", builtMpp.get().asFile.absolutePath)
            systemProperty(
                "gboard.runtimeAbiOutputDirectories",
                runtimeAbiOutputDirectories.joinToString(File.pathSeparator) { directory ->
                    directory.get().relativeTo(projectDir).invariantSeparatorsPath
                },
            )
            systemProperty(
                "gboard.compiledPatchClasses",
                compiledPatchClasses.get().asFile
                    .relativeTo(projectDir)
                    .invariantSeparatorsPath,
            )
        }
    }

    named("compileKotlin") {
        dependsOn(generatePatchBuildInfo, generateGboardVersionBindings)
    }

    named("processResources") {
        dependsOn(generatePreviewAssetsIndex)
    }

    named("sourcesJar") {
        dependsOn(
            generatePatchBuildInfo,
            generateGboardVersionBindings,
            generatePreviewAssetsIndex
        )
    }

    val patchesFile = jar.flatMap { it.archiveFile }

    register<JavaExec>("generatePatchesList") {
        description = "Build patch with patch list"
        dependsOn(build)
        classpath = sourceSets["main"].runtimeClasspath + patchListGeneratorClasspath
        mainClass.set("util.PatchListGeneratorKt")
        argumentProviders.add(CommandLineArgumentProvider {
            listOf(patchesFile.get().asFile.absolutePath)
        })
    }

    val desugarPatchesClasses = register("desugarPatchesClasses") {
        val classpath = sourceSets["main"].compileClasspath
        val output = layout.buildDirectory.file("animalsniffer/patches-desugared.jar")

        inputs.file(patchesFile)
        inputs.files(classpath)
        outputs.file(output)

        doLast {
            val patchesPath = patchesFile.get().asFile.toPath()
            val outputPath = output.get().asFile.toPath()

            D8.run(
                D8Command.builder()
                    .addProgramResourceProvider(ArchiveResourceProvider.fromArchive(patchesPath, true))
                    .addClasspathFiles(classpath.files.filter { it.exists() }.map { it.toPath() })
                    .setMode(CompilationMode.DEBUG)
                    .setMinApiLevel(26)
                    .setOutput(outputPath, OutputMode.ClassFile)
                    .build()
            )
        }
    }

    val extractPatchesClasses = register<Sync>("extractPatchesClasses") {
        from(desugarPatchesClasses.map { zipTree(it.outputs.files.singleFile) }) {
            include("**/*.class")
        }
        into(layout.buildDirectory.dir("animalsniffer/patches-classes"))
    }

    val checkAndroidApi = register<AnimalSniffer>("checkAndroidApi") {
        description = "Checks that the patches file only uses APIs available on Android."
        group = "verification"
        source(extractPatchesClasses)
        classpath = sourceSets["main"].compileClasspath
        animalsnifferSignatures = configurations["signature"]
        animalsnifferClasspath = configurations["animalsniffer"]
        sourcesDirs = sourceSets["main"].allSource.sourceDirectories
        reports.text.outputLocation = layout.buildDirectory.file("reports/animalsniffer/patches.text")
        reports.csv.outputLocation = layout.buildDirectory.file("reports/animalsniffer/patches.csv")
    }

    check {
        dependsOn(checkAndroidApi)
    }

    named("buildAndroid") {
        dependsOn(checkAndroidApi)
    }
}

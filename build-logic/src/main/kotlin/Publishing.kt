import org.gradle.api.Project
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication

/**
 * Adds the repository under the root build directory that the tests of the Gradle plugin resolve
 * the UILens KMP modules from, the way a user's build resolves them from a real one.
 */
internal fun Project.publishToTestRepository() {
    pluginManager.apply("maven-publish")
    extensions.getByType(PublishingExtension::class.java).repositories.maven {
        name = "test"
        url = uri(rootDir.resolve("build/test-repo"))
    }
}

/**
 * Publishes a JVM module as a library. Not for the module of the Gradle plugin:
 * java-gradle-plugin declares its publication itself.
 */
fun Project.publishJavaLibrary() {
    extensions.getByType(PublishingExtension::class.java).publications.create("maven", MavenPublication::class.java) {
        from(components.getByName("java"))
    }
}

import org.jetbrains.intellij.platform.gradle.TestFrameworkType

plugins {
	java
	id("org.jetbrains.intellij.platform") version "2.20.1"
}

group = "io.github.svene"
version = "0.1.0"

repositories {
	mavenCentral()
	intellijPlatform { defaultRepositories() }
}

dependencies {
	intellijPlatform {
		val ideHome = providers.gradleProperty("ideHome")
		if (ideHome.isPresent) local(ideHome) else intellijIdea(providers.gradleProperty("ideVersion"))
		bundledPlugin("com.intellij.java")
		testFramework(TestFrameworkType.Platform)
		testFramework(TestFrameworkType.Plugin.Java)
	}
	testImplementation("junit:junit:4.13.2")
}

java { toolchain { languageVersion = JavaLanguageVersion.of(25) } }

// The plugin finds out with the translator's HtmlContext how each value is escaped, and that needs the runtime's Kind.
sourceSets.main { java.srcDirs("../jablona-translator/src/main/java", "../jablona/src/main/java") }

intellijPlatform {
	buildSearchableOptions = false
	pluginConfiguration {
		ideaVersion {
			sinceBuild = "263"
			untilBuild = provider { null }
		}
	}
	pluginVerification { ides { current() } }
}

tasks.test {
	systemProperty("jablona.repo", file("..").absolutePath)
	inputs.dir("../example/inbound-http/src")
	inputs.dir("../hono-comparison/src")
	inputs.dir("../jablona/src")
}

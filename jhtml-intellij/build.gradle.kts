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
		local(providers.gradleProperty("ideHome"))
		bundledPlugin("com.intellij.java")
		testFramework(TestFrameworkType.Platform)
		testFramework(TestFrameworkType.Plugin.Java)
	}
	testImplementation("junit:junit:4.13.2")
}

java { toolchain { languageVersion = JavaLanguageVersion.of(25) } }

// The tests compare the plugin's view of a template with what the real translator makes of it.
sourceSets.test { java.srcDir("../jhtml-translator/src/main/java") }

intellijPlatform {
	buildSearchableOptions = false
	pluginConfiguration {
		ideaVersion {
			sinceBuild = "263"
			untilBuild = provider { null }
		}
	}
}

tasks.test {
	systemProperty("jhtml.repo", file("..").absolutePath)
	inputs.dir("../example/inbound-http/src")
	inputs.dir("../hono-comparison/src")
	inputs.dir("../jhtml/src")
}

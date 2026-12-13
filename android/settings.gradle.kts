pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { google(); mavenCentral() } }
rootProject.name = "admatai"
include(":app")
include(":ui")
project(":ui").projectDir = file("../ui")

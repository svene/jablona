package io.github.svene.jhtml.quarkus.deployment;

import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.builditem.FeatureBuildItem;

class JhtmlProcessor {
	@BuildStep
	FeatureBuildItem feature() { return new FeatureBuildItem("jhtml"); }
}

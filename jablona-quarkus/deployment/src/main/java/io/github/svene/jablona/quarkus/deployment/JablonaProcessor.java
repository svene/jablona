package io.github.svene.jablona.quarkus.deployment;

import io.github.svene.jablona.Html;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.builditem.FeatureBuildItem;
import io.quarkus.resteasy.reactive.spi.MessageBodyWriterBuildItem;
import jakarta.ws.rs.RuntimeType;
import jakarta.ws.rs.core.MediaType;
import java.util.List;

class JablonaProcessor {
	@BuildStep
	FeatureBuildItem feature() { return new FeatureBuildItem("jablona"); }

	/** The writer by its name, as it cannot be loaded without Quarkus REST. Nothing reads the build item then. */
	@BuildStep
	MessageBodyWriterBuildItem writer() {
		return new MessageBodyWriterBuildItem.Builder("io.github.svene.jablona.quarkus.HtmlWriter", Html.class.getName())
			.setMediaTypeStrings(List.of(MediaType.TEXT_HTML)).setRuntimeType(RuntimeType.SERVER).setBuiltin(true).build();
	}
}

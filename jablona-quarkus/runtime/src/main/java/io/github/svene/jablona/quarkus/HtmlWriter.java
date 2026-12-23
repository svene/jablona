package io.github.svene.jablona.quarkus;

import io.github.svene.jablona.Html;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.MultivaluedMap;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.annotation.Annotation;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import org.jboss.resteasy.reactive.server.spi.ResteasyReactiveResourceInfo;
import org.jboss.resteasy.reactive.server.spi.ServerMessageBodyWriter;
import org.jboss.resteasy.reactive.server.spi.ServerRequestContext;

/** Lets a resource method return Html. Always UTF-8, as Quarkus does it for a String. */
public class HtmlWriter implements ServerMessageBodyWriter<Html> {
	@Override public boolean isWriteable(Class<?> type, Type genericType, ResteasyReactiveResourceInfo target, MediaType mediaType) { return type == Html.class; }
	@Override public boolean isWriteable(Class<?> type, Type genericType, Annotation[] annotations, MediaType mediaType) { return type == Html.class; }

	@Override
	public void writeResponse(Html html, Type genericType, ServerRequestContext context) {
		context.serverResponse().end(html.value());
	}

	/** Only used if the application has a WriterInterceptor. */
	@Override
	public void writeTo(Html html, Class<?> type, Type genericType, Annotation[] annotations, MediaType mediaType, MultivaluedMap<String, Object> headers, OutputStream out) throws IOException {
		out.write(html.value().getBytes(StandardCharsets.UTF_8));
	}
}

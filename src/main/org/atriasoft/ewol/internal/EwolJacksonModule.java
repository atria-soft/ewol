package org.atriasoft.ewol.internal;

import java.io.IOException;
import java.util.Locale;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.widget.Alignment;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.deser.std.StdDeserializer;
import com.fasterxml.jackson.databind.module.SimpleModule;

public class EwolJacksonModule extends SimpleModule {

	public EwolJacksonModule() {
		super("EwolJacksonModule");

		addDeserializer(Insets.class, new StdDeserializer<Insets>(Insets.class) {
			@Override
			public Insets deserialize(final JsonParser p, final DeserializationContext ctxt) throws IOException {
				return Insets.valueOf(p.getValueAsString());
			}
		});

		addDeserializer(BorderRadius.class, new StdDeserializer<BorderRadius>(BorderRadius.class) {
			@Override
			public BorderRadius deserialize(final JsonParser p, final DeserializationContext ctxt) throws IOException {
				return BorderRadius.valueOf(p.getValueAsString());
			}
		});

		addDeserializer(Color.class, new StdDeserializer<Color>(Color.class) {
			@Override
			public Color deserialize(final JsonParser p, final DeserializationContext ctxt) throws IOException {
				try {
					return Color.valueOf(p.getValueAsString());
				} catch (final Exception e) {
					throw new IOException("Failed to parse Color: " + p.getValueAsString(), e);
				}
			}
		});

		// align="center", "top-left", "TOP_LEFT"...
		addDeserializer(Alignment.class, new StdDeserializer<Alignment>(Alignment.class) {
			@Override
			public Alignment deserialize(final JsonParser p, final DeserializationContext ctxt) throws IOException {
				final String value = p.getValueAsString();
				try {
					return Alignment.valueOf(value.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
				} catch (final IllegalArgumentException ex) {
					throw new IOException("Unknown alignment: " + value, ex);
				}
			}
		});

		addDeserializer(Uri.class, new StdDeserializer<Uri>(Uri.class) {
			@Override
			public Uri deserialize(final JsonParser p, final DeserializationContext ctxt) throws IOException {
				return Uri.valueOf(p.getValueAsString());
			}
		});
	}
}

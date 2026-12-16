package com.acromere.zerra.theme;

import lombok.Getter;

/**
 * The application color themes.
 *
 * <p>A {@code Theme} pairs a named color scheme with the JavaFX system CSS
 * rule that controls the text background color. The two built-in themes,
 * {@link #DARK} and {@link #LIGHT}, select light-on-dark and
 * dark-on-light rendering respectively.</p>
 */
@Getter
public enum Theme {

	/**
	 * The dark theme, rendering light text on a dark background.
	 */
	DARK( "-fx-text-background-color: #E0E0E0FF;" ),
	/**
	 * The light theme, rendering dark text on a light background.
	 */
	LIGHT( "-fx-text-background-color: #202020FF;" );

	private final String fxTextBackgroundColor;

	/**
	 * Creates a theme with the given JavaFX text background style rule.
	 * @param text The {@code -fx-text-background-color} CSS value for the theme.
	 */
	Theme( String text ) {
		this.fxTextBackgroundColor = text;
	}

}

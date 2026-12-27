/**
 * Publishes every item's base value as small JSON files to a GitHub repository, which the Skysong
 * wiki reads. The file names and their shape ({@link org.skysongdev.skysongEconomy.wiki.PriceFiles})
 * are the only thing the wiki depends on: tell Agustín before changing them.
 * <p>
 * Everything here except the feature class is free of Bukkit classes, so it can be tested on its own.
 */
package org.skysongdev.skysongEconomy.wiki;

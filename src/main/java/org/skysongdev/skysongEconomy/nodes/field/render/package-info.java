/**
 * Drawing a planned field into the world and taking it out again. The
 * {@link org.skysongdev.skysongEconomy.nodes.field.render.FieldRenderer} writes every change to a
 * {@link org.skysongdev.skysongEconomy.nodes.field.render.FieldJournal} and saves it before the
 * first block changes, so a field can always be cleared exactly, also after a restart or a crash.
 * The world is only reached through
 * {@link org.skysongdev.skysongEconomy.nodes.field.render.FieldCanvas}, so all of it is unit tested.
 */
package org.skysongdev.skysongEconomy.nodes.field.render;

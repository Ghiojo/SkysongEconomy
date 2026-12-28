/**
 * Works out what a look puts where on a field. The
 * {@link org.skysongdev.skysongEconomy.nodes.field.plan.FieldPlanner} takes a field's cells, a look
 * and a seed, and returns a {@link org.skysongdev.skysongEconomy.nodes.field.plan.FieldPlan}: the
 * ground blocks, the placed pieces and the animals' cells. It reads the world through a
 * {@link org.skysongdev.skysongEconomy.nodes.field.plan.FieldSurvey} and changes nothing. The same
 * input always gives the same plan. No server classes, so it is unit tested with drawn fields.
 */
package org.skysongdev.skysongEconomy.nodes.field.plan;

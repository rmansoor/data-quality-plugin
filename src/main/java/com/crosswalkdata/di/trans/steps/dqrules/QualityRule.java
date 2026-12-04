package com.crosswalkdata.di.trans.steps.dqrules;

import org.pentaho.di.core.injection.Injection;

/**
 * One data quality rule as configured: a name, the field it checks, the check, its parameters and its severity.
 *
 * <p>Parameters by check: {@code range} min / max (either may be empty); {@code regex} pattern; {@code in_list}
 * comma-separated values; {@code length} min / max characters; {@code compare_field} operator (=, &lt;&gt;, &lt;, &lt;=,
 * &gt;, &gt;=) / other field. {@code not_null} and {@code unique} take none.</p>
 */
public class QualityRule implements Cloneable {

  @Injection( name = "RULE_NAME", group = "RULES" ) private String name;
  @Injection( name = "RULE_FIELD", group = "RULES" ) private String field;
  @Injection( name = "RULE_CHECK", group = "RULES" ) private String check;
  @Injection( name = "RULE_PARAMETER_1", group = "RULES" ) private String parameter1;
  @Injection( name = "RULE_PARAMETER_2", group = "RULES" ) private String parameter2;
  /** ERROR (default) or WARNING. */
  @Injection( name = "RULE_SEVERITY", group = "RULES" ) private String severity = "ERROR";

  public QualityRule() {
  }

  public QualityRule( String name, String field, String check, String parameter1, String parameter2,
                      String severity ) {
    this.name = name;
    this.field = field;
    this.check = check;
    this.parameter1 = parameter1;
    this.parameter2 = parameter2;
    this.severity = severity;
  }

  public String getName() { return name; }
  public void setName( String v ) { name = v; }
  public String getField() { return field; }
  public void setField( String v ) { field = v; }
  public String getCheck() { return check; }
  public void setCheck( String v ) { check = v; }
  public String getParameter1() { return parameter1; }
  public void setParameter1( String v ) { parameter1 = v; }
  public String getParameter2() { return parameter2; }
  public void setParameter2( String v ) { parameter2 = v; }
  public String getSeverity() { return severity; }
  public void setSeverity( String v ) { severity = v; }

  /** The name used in dq_failed_rules: the configured name, or field:check. */
  public String label() {
    return name == null || name.trim().isEmpty() ? field + ":" + check : name.trim();
  }

  @Override
  public QualityRule clone() {
    try {
      return (QualityRule) super.clone();
    } catch ( CloneNotSupportedException e ) {
      throw new IllegalStateException( e );
    }
  }
}

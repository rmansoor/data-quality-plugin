package com.crosswalkdata.di.trans.steps.dqrules;

import org.pentaho.di.core.exception.KettleException;
import org.pentaho.di.core.exception.KettleValueException;
import org.pentaho.di.core.row.RowMetaInterface;
import org.pentaho.di.core.row.ValueMetaInterface;
import org.pentaho.di.core.row.value.ValueMetaString;
import org.pentaho.di.core.variables.VariableSpace;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * A rule compiled against a stream layout: parameters are parsed once (bounds converted to the field's type, the
 * regular expression compiled, the list loaded), then {@link #passes(Object[])} is called per row. Apart from
 * {@code not_null}, a null value passes: completeness is a rule of its own.
 */
public final class RuleChecker {

  public enum Check { NOT_NULL, UNIQUE, RANGE, REGEX, IN_LIST, LENGTH, COMPARE_FIELD }

  private final QualityRule rule;
  private final Check check;
  private final boolean error;
  private final int index;
  private final ValueMetaInterface meta;
  private Object min;
  private Object max;
  private Pattern pattern;
  private Set<String> allowed;
  private Long minLength;
  private Long maxLength;
  private String operator;
  private int otherIndex = -1;
  private ValueMetaInterface otherMeta;
  private final Set<Object> seen = new HashSet<>();
  private long failures;

  private RuleChecker( QualityRule rule, Check check, boolean error, int index, ValueMetaInterface meta ) {
    this.rule = rule;
    this.check = check;
    this.error = error;
    this.index = index;
    this.meta = meta;
  }

  public static Check check( String configured ) {
    try {
      return Check.valueOf( configured == null ? "" : configured.trim().toUpperCase( Locale.ROOT ) );
    } catch ( IllegalArgumentException e ) {
      return null;
    }
  }

  public static String[] checkCodes() {
    return Arrays.stream( Check.values() ).map( c -> c.name().toLowerCase( Locale.ROOT ) ).toArray( String[]::new );
  }

  /** Compiles a rule; configuration problems are reported here, before any row is processed. */
  public static RuleChecker compile( QualityRule rule, RowMetaInterface layout, VariableSpace space )
    throws KettleException {
    String label = rule.label();
    Check check = check( rule.getCheck() );
    if ( check == null ) {
      throw new KettleException( "Rule '" + label + "': unknown check '" + rule.getCheck() + "'; use one of "
        + String.join( ", ", checkCodes() ) );
    }
    String field = space.environmentSubstitute( rule.getField() );
    int index = layout.indexOfValue( field );
    if ( index < 0 ) {
      throw new KettleException( "Rule '" + label + "': field '" + field + "' is not in the incoming stream" );
    }
    String severity = rule.getSeverity() == null ? "ERROR" : rule.getSeverity().trim().toUpperCase( Locale.ROOT );
    if ( !severity.isEmpty() && !"ERROR".equals( severity ) && !"WARNING".equals( severity ) ) {
      throw new KettleException( "Rule '" + label + "': severity must be ERROR or WARNING, not '" + rule.getSeverity() + "'" );
    }
    RuleChecker c = new RuleChecker( rule, check, !"WARNING".equals( severity ), index, layout.getValueMeta( index ) );
    String p1 = space.environmentSubstitute( rule.getParameter1() );
    String p2 = space.environmentSubstitute( rule.getParameter2() );
    switch ( check ) {
      case RANGE:
        if ( blank( p1 ) && blank( p2 ) ) {
          throw new KettleException( "Rule '" + label + "': a range needs a minimum, a maximum or both" );
        }
        c.min = bound( c.meta, p1, label );
        c.max = bound( c.meta, p2, label );
        break;
      case REGEX:
        if ( blank( p1 ) ) {
          throw new KettleException( "Rule '" + label + "': a regex check needs a pattern" );
        }
        try {
          c.pattern = Pattern.compile( p1 );
        } catch ( PatternSyntaxException e ) {
          throw new KettleException( "Rule '" + label + "': invalid regular expression: " + e.getDescription() );
        }
        break;
      case IN_LIST:
        if ( blank( p1 ) ) {
          throw new KettleException( "Rule '" + label + "': an in_list check needs comma-separated values" );
        }
        c.allowed = new HashSet<>();
        for ( String v : p1.split( "," ) ) {
          c.allowed.add( v.trim() );
        }
        break;
      case LENGTH:
        c.minLength = blank( p1 ) ? null : number( p1, label );
        c.maxLength = blank( p2 ) ? null : number( p2, label );
        if ( c.minLength == null && c.maxLength == null ) {
          throw new KettleException( "Rule '" + label + "': a length check needs a minimum, a maximum or both" );
        }
        break;
      case COMPARE_FIELD:
        c.operator = blank( p1 ) ? "" : p1.trim();
        if ( !Arrays.asList( "=", "<>", "!=", "<", "<=", ">", ">=" ).contains( c.operator ) ) {
          throw new KettleException( "Rule '" + label + "': operator must be =, <>, <, <=, > or >=, not '" + p1 + "'" );
        }
        c.otherIndex = layout.indexOfValue( p2 );
        if ( c.otherIndex < 0 ) {
          throw new KettleException( "Rule '" + label + "': field '" + p2 + "' to compare with is not in the stream" );
        }
        c.otherMeta = layout.getValueMeta( c.otherIndex );
        break;
      default:
        break;
    }
    return c;
  }

  /** True when the row passes; a failure is counted. */
  public boolean passes( Object[] row ) throws KettleValueException {
    boolean ok = evaluate( row );
    if ( !ok ) {
      failures++;
    }
    return ok;
  }

  private boolean evaluate( Object[] row ) throws KettleValueException {
    Object value = row[ index ];
    boolean isNull = value == null || meta.isNull( value );
    if ( check == Check.NOT_NULL ) {
      return !isNull;
    }
    if ( isNull ) {
      return true;
    }
    switch ( check ) {
      case UNIQUE:
        return seen.add( meta.getString( value ) );
      case RANGE:
        return ( min == null || meta.compare( value, min ) >= 0 ) && ( max == null || meta.compare( value, max ) <= 0 );
      case REGEX:
        return pattern.matcher( meta.getString( value ) ).matches();
      case IN_LIST:
        return allowed.contains( meta.getString( value ).trim() );
      case LENGTH: {
        String s = meta.getString( value );
        long length = s.codePointCount( 0, s.length() );
        return ( minLength == null || length >= minLength ) && ( maxLength == null || length <= maxLength );
      }
      case COMPARE_FIELD: {
        Object other = row[ otherIndex ];
        if ( other == null || otherMeta.isNull( other ) ) {
          return true;
        }
        int cmp = meta.compare( value, otherMeta, other );
        switch ( operator ) {
          case "=": return cmp == 0;
          case "<>":
          case "!=": return cmp != 0;
          case "<": return cmp < 0;
          case "<=": return cmp <= 0;
          case ">": return cmp > 0;
          default: return cmp >= 0;
        }
      }
      default:
        return true;
    }
  }

  public boolean isError() {
    return error;
  }

  public String label() {
    return rule.label();
  }

  public long getFailures() {
    return failures;
  }

  /** Converts a bound to the field's type with PDI's own conversion (dates as yyyy-MM-dd or the field's format). */
  private static Object bound( ValueMetaInterface meta, String text, String label ) throws KettleException {
    if ( blank( text ) ) {
      return null;
    }
    ValueMetaString source = new ValueMetaString( "bound" );
    if ( meta.isDate() ) {
      source.setConversionMask( text.trim().length() > 10 ? "yyyy-MM-dd HH:mm:ss" : "yyyy-MM-dd" );
    }
    try {
      return meta.convertData( source, text.trim() );
    } catch ( KettleValueException e ) {
      throw new KettleException( "Rule '" + label + "': '" + text + "' is not a valid " + meta.getTypeDesc() + " bound" );
    }
  }

  private static Long number( String text, String label ) throws KettleException {
    try {
      return Long.parseLong( text.trim() );
    } catch ( NumberFormatException e ) {
      throw new KettleException( "Rule '" + label + "': '" + text + "' is not a whole number" );
    }
  }

  private static boolean blank( String s ) {
    return s == null || s.trim().isEmpty();
  }

  static List<String> failedLabels( List<RuleChecker> checkers, boolean[] failed ) {
    List<String> out = new ArrayList<>();
    for ( int i = 0; i < failed.length; i++ ) {
      if ( failed[ i ] ) {
        out.add( checkers.get( i ).label() );
      }
    }
    return out;
  }
}

package com.crosswalkdata.di.trans.steps.dqrules;

import com.crosswalkdata.di.trans.steps.schemadrift.SchemaDriftGuardMeta;
import org.junit.BeforeClass;
import org.junit.Test;
import org.pentaho.di.core.KettleClientEnvironment;
import org.pentaho.di.core.exception.KettleException;
import org.pentaho.di.core.row.RowMeta;
import org.pentaho.di.core.row.value.ValueMetaBigNumber;
import org.pentaho.di.core.row.value.ValueMetaDate;
import org.pentaho.di.core.row.value.ValueMetaInteger;
import org.pentaho.di.core.row.value.ValueMetaString;
import org.pentaho.di.core.variables.Variables;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class RuleCheckerTest {

  private static RowMeta layout;

  @BeforeClass
  public static void init() throws Exception {
    KettleClientEnvironment.init();
    layout = new RowMeta();
    layout.addValueMeta( new ValueMetaInteger( "id" ) );
    layout.addValueMeta( new ValueMetaString( "email" ) );
    layout.addValueMeta( new ValueMetaBigNumber( "amount" ) );
    layout.addValueMeta( new ValueMetaString( "status" ) );
    layout.addValueMeta( new ValueMetaDate( "ordered" ) );
    layout.addValueMeta( new ValueMetaDate( "shipped" ) );
  }

  private static RuleChecker rule( String field, String check, String p1, String p2 ) throws KettleException {
    return RuleChecker.compile( new QualityRule( null, field, check, p1, p2, "ERROR" ), layout, new Variables() );
  }

  private static Object[] row( Long id, String email, String amount, String status, String ordered, String shipped )
    throws Exception {
    SimpleDateFormat f = new SimpleDateFormat( "yyyy-MM-dd" );
    return new Object[] { id, email, amount == null ? null : new BigDecimal( amount ), status,
      ordered == null ? null : f.parse( ordered ), shipped == null ? null : f.parse( shipped ) };
  }

  @Test
  public void everyCheckDecidesCorrectly() throws Exception {
    Object[] good = row( 1L, "a@b.com", "10.50", "OPEN", "2026-12-01", "2026-12-03" );
    Object[] bad = row( null, "not-an-email", "-1", "LOST", "2026-12-05", "2026-12-03" );
    assertTrue( rule( "id", "not_null", null, null ).passes( good ) );
    assertFalse( rule( "id", "not_null", null, null ).passes( bad ) );
    assertTrue( rule( "email", "regex", "[^@\\s]+@[^@\\s]+\\.[a-z]+", null ).passes( good ) );
    assertFalse( rule( "email", "regex", "[^@\\s]+@[^@\\s]+\\.[a-z]+", null ).passes( bad ) );
    assertTrue( rule( "amount", "range", "0", "1000" ).passes( good ) );
    assertFalse( rule( "amount", "range", "0", null ).passes( bad ) );
    assertTrue( rule( "status", "in_list", "OPEN, SHIPPED", null ).passes( good ) );
    assertFalse( rule( "status", "in_list", "OPEN, SHIPPED", null ).passes( bad ) );
    assertTrue( rule( "email", "length", "3", "254" ).passes( good ) );
    assertFalse( rule( "status", "length", "5", null ).passes( bad ) );
    assertTrue( rule( "shipped", "compare_field", ">=", "ordered" ).passes( good ) );
    assertFalse( rule( "shipped", "compare_field", ">=", "ordered" ).passes( bad ) );
    assertTrue( rule( "ordered", "range", "2026-01-01", "2026-12-31" ).passes( good ) );
  }

  @Test
  public void nullsPassEveryCheckExceptNotNull() throws Exception {
    Object[] nulls = new Object[ 6 ];
    for ( String[] r : new String[][] { { "email", "regex", "x", null }, { "amount", "range", "0", "1" },
      { "status", "in_list", "A", null }, { "id", "unique", null, null }, { "shipped", "compare_field", ">", "ordered" } } ) {
      assertTrue( r[ 1 ], rule( r[ 0 ], r[ 1 ], r[ 2 ], r[ 3 ] ).passes( nulls ) );
    }
  }

  @Test
  public void uniqueFlagsRepeatsAndCountsFailures() throws Exception {
    RuleChecker unique = rule( "id", "unique", null, null );
    assertTrue( unique.passes( row( 1L, null, null, null, null, null ) ) );
    assertTrue( unique.passes( row( 2L, null, null, null, null, null ) ) );
    assertFalse( unique.passes( row( 1L, null, null, null, null, null ) ) );
    assertEquals( 1, unique.getFailures() );
  }

  @Test
  public void configurationErrorsAreReportedBeforeAnyRow() {
    String[][] bad = { { "nope", "not_null", null, null }, { "id", "between", null, null },
      { "email", "regex", "[unclosed", null }, { "amount", "range", null, null }, { "amount", "range", "abc", null },
      { "shipped", "compare_field", "~", "ordered" }, { "shipped", "compare_field", ">", "missing" } };
    for ( String[] r : bad ) {
      try {
        rule( r[ 0 ], r[ 1 ], r[ 2 ], r[ 3 ] );
        fail( String.join( "/", r[ 0 ], r[ 1 ] ) + " should be rejected" );
      } catch ( KettleException expected ) {
        assertTrue( expected.getMessage(), expected.getMessage().contains( "Rule '" ) );
      }
    }
  }

  @Test
  public void schemaDriftFindings() throws Exception {
    SchemaDriftGuardMeta guard = new SchemaDriftGuardMeta();
    guard.setDefault();
    guard.setContract( new String[] { "ID", "email", "amount", "region" },
      new String[] { "Integer", "String", "Number", "" }, new String[] { "Y", "Y", "Y", "N" } );
    List<String> messages = guard.compare( layout ).stream().map( f -> f.action + ": " + f.message ).collect( Collectors.toList() );
    assertTrue( messages.toString(), messages.contains( "FAIL: field 'amount' is BigNumber, expected Number" ) );
    assertTrue( messages.toString(), messages.contains( "WARN: unexpected field 'status' (String)" ) );
    assertFalse( "an optional missing field is fine", messages.toString().contains( "region" ) );
    assertFalse( "names match case-insensitively", messages.toString().contains( "'ID'" ) );

    guard.setContract( new String[] { "id", "customer_id" }, new String[] { "", "" }, new String[] { "Y", "Y" } );
    guard.setOnExtra( "DROP" );
    messages = guard.compare( layout ).stream().map( f -> f.action + ": " + f.message ).collect( Collectors.toList() );
    assertTrue( messages.contains( "FAIL: required field 'customer_id' is missing" ) );
    RowMeta out = layout.clone();
    guard.getFields( out, "g", null, null, new Variables(), null, null );
    assertEquals( "DROP keeps only contract fields", 1, out.size() );
  }
}

package com.crosswalkdata.di.trans.steps.dqrules;

import com.crosswalkdata.di.trans.steps.dataquality.PreviewCap;
import org.pentaho.di.core.Const;
import org.pentaho.di.core.exception.KettleException;
import org.pentaho.di.core.row.RowDataUtil;
import org.pentaho.di.trans.Trans;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.BaseStep;
import org.pentaho.di.trans.step.StepDataInterface;
import org.pentaho.di.trans.step.StepInterface;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.step.StepMetaInterface;

import java.util.ArrayList;
import java.util.List;

/** Checks every row against the rules, adds dq_status and dq_failed_rules, and summarises at the end. */
public class DataQualityRules extends BaseStep implements StepInterface {

  /** The license allowance for this execution (CWDI-162). */
  private PreviewCap previewCap = PreviewCap.NONE;

  private DataQualityRulesMeta meta;
  private DataQualityRulesData data;

  public DataQualityRules( StepMeta stepMeta, StepDataInterface sdi, int copyNr, TransMeta transMeta, Trans trans ) {
    super( stepMeta, sdi, copyNr, transMeta, trans );
  }

  @Override
  public boolean init( org.pentaho.di.trans.step.StepMetaInterface smi, StepDataInterface sdi ) {
    meta = (DataQualityRulesMeta) smi;
    data = (DataQualityRulesData) sdi;
    // License gate first: no connection, request or other side effect happens before it allows the run.
    try {
      previewCap = PreviewCap.start( this );
    } catch ( org.pentaho.di.core.exception.KettleException denied ) {
      logError( denied.getMessage() );
      setErrors( 1 );
      return false;
    }
    return super.init( smi, sdi );
  }

  @Override
  public boolean processRow( StepMetaInterface smi, StepDataInterface sdi ) throws KettleException {
    Object[] row = getRow();
    if ( row == null ) {
      finish();
      setOutputDone();
      return false;
    }
    if ( first ) {
      first = false;
      data.outputRowMeta = getInputRowMeta().clone();
      meta.getFields( data.outputRowMeta, getStepname(), null, null, this, repository, metaStore );
      data.checkers = new ArrayList<>();
      for ( QualityRule rule : meta.getRules() ) {
        data.checkers.add( RuleChecker.compile( rule, getInputRowMeta(), this ) );
      }
      data.failed = new boolean[ data.checkers.size() ];
    }
    boolean anyError = false;
    boolean anyWarning = false;
    for ( int i = 0; i < data.checkers.size(); i++ ) {
      RuleChecker c = data.checkers.get( i );
      data.failed[ i ] = !c.passes( row );
      if ( data.failed[ i ] ) {
        anyError |= c.isError();
        anyWarning |= !c.isError();
      }
    }
    String status = anyError ? "FAIL" : anyWarning ? "WARN" : "PASS";
    List<String> failedRules = RuleChecker.failedLabels( data.checkers, data.failed );
    data.rows++;
    data.errorRows += anyError ? 1 : 0;
    data.warningRows += !anyError && anyWarning ? 1 : 0;
    Object[] out = RowDataUtil.resizeArray( row, data.outputRowMeta.size() );
    int n = getInputRowMeta().size();
    out[ n ] = status;
    out[ n + 1 ] = failedRules.isEmpty() ? null : String.join( ", ", failedRules );
    putRow( data.outputRowMeta, out );
    return true;
  }

  /** Logs the summary and applies the quality gate. */
  private void finish() {
    if ( data.checkers == null ) {
      logBasic( "Data quality: no rows checked" );
      return;
    }
    logBasic( String.format( "Data quality: %d rows, %d PASS, %d WARN, %d FAIL", data.rows,
      data.rows - data.errorRows - data.warningRows, data.warningRows, data.errorRows ) );
    for ( RuleChecker c : data.checkers ) {
      if ( c.getFailures() > 0 ) {
        logBasic( String.format( "  %-7s %s: %d row(s) failed", c.isError() ? "ERROR" : "WARNING", c.label(),
          c.getFailures() ) );
      }
    }
    String threshold = environmentSubstitute( meta.getMaxFailedPercent() );
    if ( !Const.isEmpty( threshold ) && data.rows > 0 ) {
      double limit = Const.toDouble( threshold.trim(), -1 );
      double actual = 100.0 * data.errorRows / data.rows;
      if ( limit >= 0 && actual > limit ) {
        logError( String.format( "Quality gate failed: %.2f%% of rows have an ERROR, above the %.2f%% limit",
          actual, limit ) );
        setErrors( 1 );
        stopAll();
      }
    }
  }

  /** Not-licensed preview (CWDI-162): at most PluginLicense.PREVIEW_ROWS rows leave this step. */
  @Override
  public void putRow( org.pentaho.di.core.row.RowMetaInterface rowMeta, Object[] row )
    throws org.pentaho.di.core.exception.KettleStepException {
    if ( previewCap.admit() ) {
      super.putRow( rowMeta, row );
    }
  }
}

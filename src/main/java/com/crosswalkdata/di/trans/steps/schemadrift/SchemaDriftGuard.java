package com.crosswalkdata.di.trans.steps.schemadrift;

import com.crosswalkdata.di.trans.steps.dataquality.PreviewCap;
import org.pentaho.di.core.exception.KettleException;
import org.pentaho.di.core.row.RowDataUtil;
import org.pentaho.di.core.row.RowMeta;
import org.pentaho.di.core.row.RowMetaInterface;
import org.pentaho.di.trans.Trans;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.BaseStep;
import org.pentaho.di.trans.step.StepDataInterface;
import org.pentaho.di.trans.step.StepInterface;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.step.StepMetaInterface;

import java.util.ArrayList;
import java.util.List;

/**
 * Checks the incoming layout against the contract before any row passes. A FAIL finding stops the transformation
 * without sending a single row downstream; WARN findings are logged; DROP removes unexpected fields.
 */
public class SchemaDriftGuard extends BaseStep implements StepInterface {

  /** The license allowance for this execution (CWDI-162). */
  private PreviewCap previewCap = PreviewCap.NONE;

  private SchemaDriftGuardMeta meta;
  private SchemaDriftGuardData data;

  public SchemaDriftGuard( StepMeta stepMeta, StepDataInterface sdi, int copyNr, TransMeta transMeta, Trans trans ) {
    super( stepMeta, sdi, copyNr, transMeta, trans );
  }

  @Override
  public boolean init( StepMetaInterface smi, StepDataInterface sdi ) {
    meta = (SchemaDriftGuardMeta) smi;
    data = (SchemaDriftGuardData) sdi;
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
    if ( first ) {
      first = false;
      RowMetaInterface layout = row != null ? getInputRowMeta() : getTransMeta().getPrevStepFields( getStepMeta() );
      if ( !verify( layout == null ? new RowMeta() : layout ) ) {
        setErrors( 1 );
        stopAll();
        setOutputDone();
        return false;
      }
    }
    if ( row == null ) {
      setOutputDone();
      return false;
    }
    if ( data.keep == null ) {
      putRow( getInputRowMeta(), row );
    } else {
      Object[] out = RowDataUtil.allocateRowData( data.outputRowMeta.size() );
      for ( int i = 0; i < data.keep.length; i++ ) {
        out[ i ] = row[ data.keep[ i ] ];
      }
      putRow( data.outputRowMeta, out );
    }
    return true;
  }

  private boolean verify( RowMetaInterface layout ) throws KettleException {
    List<SchemaDriftGuardMeta.Finding> findings = meta.compare( layout );
    boolean failed = false;
    for ( SchemaDriftGuardMeta.Finding f : findings ) {
      switch ( f.action ) {
        case FAIL:
          logError( "Schema drift: " + f.message );
          failed = true;
          break;
        case WARN:
          logBasic( "Schema drift (warning): " + f.message );
          break;
        case DROP:
          logBasic( "Schema drift: dropping " + f.message );
          break;
        default:
          break;
      }
    }
    if ( failed ) {
      logError( "The incoming data does not match the approved schema; no rows were passed on" );
      return false;
    }
    if ( findings.isEmpty() ) {
      logBasic( "Schema matches the contract (" + layout.size() + " fields)" );
    }
    if ( meta.dropsExtras() ) {
      List<Integer> keep = new ArrayList<>();
      data.outputRowMeta = new RowMeta();
      for ( int i = 0; i < layout.size(); i++ ) {
        if ( meta.inContract( layout.getValueMeta( i ).getName() ) ) {
          keep.add( i );
          data.outputRowMeta.addValueMeta( layout.getValueMeta( i ) );
        }
      }
      data.keep = keep.stream().mapToInt( Integer::intValue ).toArray();
    }
    return true;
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

package com.crosswalkdata.di.trans.steps.schemadrift;

import org.pentaho.di.core.row.RowMetaInterface;
import org.pentaho.di.trans.step.BaseStepData;
import org.pentaho.di.trans.step.StepDataInterface;

/** Run-time state of one copy of the Schema Drift Guard step. */
public class SchemaDriftGuardData extends BaseStepData implements StepDataInterface {
  /** Indexes of the fields kept when extra fields are dropped; null passes rows unchanged. */
  int[] keep;
  RowMetaInterface outputRowMeta;
}

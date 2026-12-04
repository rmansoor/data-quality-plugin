package com.crosswalkdata.di.trans.steps.dqrules;

import org.pentaho.di.core.row.RowMetaInterface;
import org.pentaho.di.trans.step.BaseStepData;
import org.pentaho.di.trans.step.StepDataInterface;

import java.util.List;

/** Run-time state of one copy of the Data Quality Rules step. */
public class DataQualityRulesData extends BaseStepData implements StepDataInterface {
  RowMetaInterface outputRowMeta;
  List<RuleChecker> checkers;
  boolean[] failed;
  long rows;
  long errorRows;
  long warningRows;
}

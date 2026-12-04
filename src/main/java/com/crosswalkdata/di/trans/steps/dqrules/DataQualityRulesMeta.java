package com.crosswalkdata.di.trans.steps.dqrules;

import org.pentaho.di.core.CheckResult;
import org.pentaho.di.core.CheckResultInterface;
import org.pentaho.di.core.Const;
import org.pentaho.di.core.annotations.Step;
import org.pentaho.di.core.database.DatabaseMeta;
import org.pentaho.di.core.exception.KettleException;
import org.pentaho.di.core.exception.KettleXMLException;
import org.pentaho.di.core.injection.Injection;
import org.pentaho.di.core.injection.InjectionDeep;
import org.pentaho.di.core.injection.InjectionSupported;
import org.pentaho.di.core.row.RowMetaInterface;
import org.pentaho.di.core.row.ValueMetaInterface;
import org.pentaho.di.core.row.value.ValueMetaString;
import org.pentaho.di.core.variables.VariableSpace;
import org.pentaho.di.core.xml.XMLHandler;
import org.pentaho.di.repository.ObjectId;
import org.pentaho.di.repository.Repository;
import org.pentaho.di.trans.Trans;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.BaseStepMeta;
import org.pentaho.di.trans.step.StepDataInterface;
import org.pentaho.di.trans.step.StepInterface;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.step.StepMetaInterface;
import org.pentaho.metastore.api.IMetaStore;
import org.w3c.dom.Node;

import java.util.List;

/** Settings of the "Data Quality Rules" step. */
@Step(
  id = "DataQualityRules",
  name = "DataQualityRules.Name",
  description = "DataQualityRules.Description",
  image = "com/crosswalkdata/di/trans/steps/dqrules/data-quality-rules.svg",
  categoryDescription = "i18n:org.pentaho.di.trans.step:BaseStep.Category.DataQuality",
  i18nPackageName = "com.crosswalkdata.di.trans.steps.dqrules",
  documentationUrl = "DataQualityRules.DocumentationURL" )
@InjectionSupported( localizationPrefix = "DataQualityRules.Injection.", groups = { "RULES" } )
public class DataQualityRulesMeta extends BaseStepMeta implements StepMetaInterface {

  @InjectionDeep private QualityRule[] rules = new QualityRule[ 0 ];
  @Injection( name = "STATUS_FIELD" ) private String statusField = "dq_status";
  @Injection( name = "FAILED_RULES_FIELD" ) private String failedRulesField = "dq_failed_rules";
  /** Fail the transformation when more than this percentage of rows has an ERROR; empty = never. */
  @Injection( name = "MAX_FAILED_PERCENT" ) private String maxFailedPercent;

  @Override
  public void setDefault() {
    rules = new QualityRule[ 0 ];
    statusField = "dq_status";
    failedRulesField = "dq_failed_rules";
    maxFailedPercent = null;
  }

  @Override
  public Object clone() {
    DataQualityRulesMeta copy = (DataQualityRulesMeta) super.clone();
    copy.rules = new QualityRule[ rules.length ];
    for ( int i = 0; i < rules.length; i++ ) {
      copy.rules[ i ] = rules[ i ].clone();
    }
    return copy;
  }

  @Override
  public void getFields( RowMetaInterface row, String origin, RowMetaInterface[] info, StepMeta nextStep,
                         VariableSpace space, Repository repository, IMetaStore metaStore ) {
    for ( String name : new String[] { statusField, failedRulesField } ) {
      ValueMetaInterface v = new ValueMetaString( space.environmentSubstitute( name ) );
      v.setOrigin( origin );
      row.addValueMeta( v );
    }
  }

  @Override
  public String getXML() {
    StringBuilder x = new StringBuilder();
    x.append( "    " ).append( XMLHandler.addTagValue( "status_field", statusField ) );
    x.append( "    " ).append( XMLHandler.addTagValue( "failed_rules_field", failedRulesField ) );
    x.append( "    " ).append( XMLHandler.addTagValue( "max_failed_percent", maxFailedPercent ) );
    x.append( "    <rules>" ).append( Const.CR );
    for ( QualityRule r : rules ) {
      x.append( "      <rule>" ).append( XMLHandler.addTagValue( "name", r.getName(), false ) )
        .append( XMLHandler.addTagValue( "field", r.getField(), false ) )
        .append( XMLHandler.addTagValue( "check", r.getCheck(), false ) )
        .append( XMLHandler.addTagValue( "parameter1", r.getParameter1(), false ) )
        .append( XMLHandler.addTagValue( "parameter2", r.getParameter2(), false ) )
        .append( XMLHandler.addTagValue( "severity", r.getSeverity(), false ) ).append( "</rule>" ).append( Const.CR );
    }
    x.append( "    </rules>" ).append( Const.CR );
    return x.toString();
  }

  @Override
  public void loadXML( Node stepnode, List<DatabaseMeta> databases, IMetaStore metaStore ) throws KettleXMLException {
    try {
      statusField = Const.NVL( XMLHandler.getTagValue( stepnode, "status_field" ), "dq_status" );
      failedRulesField = Const.NVL( XMLHandler.getTagValue( stepnode, "failed_rules_field" ), "dq_failed_rules" );
      maxFailedPercent = XMLHandler.getTagValue( stepnode, "max_failed_percent" );
      Node rulesNode = XMLHandler.getSubNode( stepnode, "rules" );
      int n = XMLHandler.countNodes( rulesNode, "rule" );
      rules = new QualityRule[ n ];
      for ( int i = 0; i < n; i++ ) {
        Node r = XMLHandler.getSubNodeByNr( rulesNode, "rule", i );
        rules[ i ] = new QualityRule( XMLHandler.getTagValue( r, "name" ), XMLHandler.getTagValue( r, "field" ),
          XMLHandler.getTagValue( r, "check" ), XMLHandler.getTagValue( r, "parameter1" ),
          XMLHandler.getTagValue( r, "parameter2" ), XMLHandler.getTagValue( r, "severity" ) );
      }
    } catch ( Exception e ) {
      throw new KettleXMLException( "Unable to load the Data Quality Rules step from XML", e );
    }
  }

  @Override
  public void saveRep( Repository rep, IMetaStore metaStore, ObjectId transId, ObjectId stepId ) throws KettleException {
    rep.saveStepAttribute( transId, stepId, "status_field", statusField );
    rep.saveStepAttribute( transId, stepId, "failed_rules_field", failedRulesField );
    rep.saveStepAttribute( transId, stepId, "max_failed_percent", maxFailedPercent );
    for ( int i = 0; i < rules.length; i++ ) {
      rep.saveStepAttribute( transId, stepId, i, "rule_name", rules[ i ].getName() );
      rep.saveStepAttribute( transId, stepId, i, "rule_field", rules[ i ].getField() );
      rep.saveStepAttribute( transId, stepId, i, "rule_check", rules[ i ].getCheck() );
      rep.saveStepAttribute( transId, stepId, i, "rule_parameter1", rules[ i ].getParameter1() );
      rep.saveStepAttribute( transId, stepId, i, "rule_parameter2", rules[ i ].getParameter2() );
      rep.saveStepAttribute( transId, stepId, i, "rule_severity", rules[ i ].getSeverity() );
    }
  }

  @Override
  public void readRep( Repository rep, IMetaStore metaStore, ObjectId stepId, List<DatabaseMeta> databases )
    throws KettleException {
    statusField = Const.NVL( rep.getStepAttributeString( stepId, "status_field" ), "dq_status" );
    failedRulesField = Const.NVL( rep.getStepAttributeString( stepId, "failed_rules_field" ), "dq_failed_rules" );
    maxFailedPercent = rep.getStepAttributeString( stepId, "max_failed_percent" );
    int n = rep.countNrStepAttributes( stepId, "rule_field" );
    rules = new QualityRule[ n ];
    for ( int i = 0; i < n; i++ ) {
      rules[ i ] = new QualityRule( rep.getStepAttributeString( stepId, i, "rule_name" ),
        rep.getStepAttributeString( stepId, i, "rule_field" ), rep.getStepAttributeString( stepId, i, "rule_check" ),
        rep.getStepAttributeString( stepId, i, "rule_parameter1" ),
        rep.getStepAttributeString( stepId, i, "rule_parameter2" ),
        rep.getStepAttributeString( stepId, i, "rule_severity" ) );
    }
  }

  @Override
  public void check( List<CheckResultInterface> remarks, TransMeta transMeta, StepMeta stepMeta, RowMetaInterface prev,
                     String[] input, String[] output, RowMetaInterface info, VariableSpace space, Repository repository,
                     IMetaStore metaStore ) {
    if ( rules.length == 0 ) {
      remarks.add( new CheckResult( CheckResultInterface.TYPE_RESULT_WARNING, "No data quality rules are configured", stepMeta ) );
    }
    if ( prev != null && !prev.isEmpty() ) {
      for ( QualityRule r : rules ) {
        try {
          RuleChecker.compile( r, prev, space );
        } catch ( KettleException e ) {
          remarks.add( new CheckResult( CheckResultInterface.TYPE_RESULT_ERROR, e.getSuperMessage(), stepMeta ) );
        }
      }
    }
  }

  @Override
  public StepInterface getStep( StepMeta stepMeta, StepDataInterface data, int copyNr, TransMeta transMeta, Trans trans ) {
    return new DataQualityRules( stepMeta, data, copyNr, transMeta, trans );
  }

  @Override
  public StepDataInterface getStepData() {
    return new DataQualityRulesData();
  }

  @Override
  public String getDialogClassName() {
    return "com.crosswalkdata.di.ui.trans.steps.dqrules.DataQualityRulesDialog";
  }

  public QualityRule[] getRules() { return rules; }
  public void setRules( QualityRule[] v ) { rules = v == null ? new QualityRule[ 0 ] : v; }
  public String getStatusField() { return statusField; }
  public void setStatusField( String v ) { statusField = v; }
  public String getFailedRulesField() { return failedRulesField; }
  public void setFailedRulesField( String v ) { failedRulesField = v; }
  public String getMaxFailedPercent() { return maxFailedPercent; }
  public void setMaxFailedPercent( String v ) { maxFailedPercent = v; }
}

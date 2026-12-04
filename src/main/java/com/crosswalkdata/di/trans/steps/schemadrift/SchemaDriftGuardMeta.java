package com.crosswalkdata.di.trans.steps.schemadrift;

import org.pentaho.di.core.CheckResult;
import org.pentaho.di.core.CheckResultInterface;
import org.pentaho.di.core.Const;
import org.pentaho.di.core.annotations.Step;
import org.pentaho.di.core.database.DatabaseMeta;
import org.pentaho.di.core.exception.KettleException;
import org.pentaho.di.core.exception.KettleXMLException;
import org.pentaho.di.core.injection.Injection;
import org.pentaho.di.core.injection.InjectionSupported;
import org.pentaho.di.core.row.RowMetaInterface;
import org.pentaho.di.core.row.ValueMetaInterface;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Settings of the "Schema Drift Guard" step: the approved contract and what to do when a feed deviates. */
@Step(
  id = "SchemaDriftGuard",
  name = "SchemaDriftGuard.Name",
  description = "SchemaDriftGuard.Description",
  image = "com/crosswalkdata/di/trans/steps/schemadrift/schema-drift-guard.svg",
  categoryDescription = "i18n:org.pentaho.di.trans.step:BaseStep.Category.DataQuality",
  i18nPackageName = "com.crosswalkdata.di.trans.steps.schemadrift",
  documentationUrl = "SchemaDriftGuard.DocumentationURL" )
@InjectionSupported( localizationPrefix = "SchemaDriftGuard.Injection.", groups = { "CONTRACT" } )
public class SchemaDriftGuardMeta extends BaseStepMeta implements StepMetaInterface {

  public enum Action { FAIL, WARN, IGNORE, DROP }

  @Injection( name = "FIELD_NAME", group = "CONTRACT" ) private String[] names = new String[ 0 ];
  /** PDI type name, or empty for any type. */
  @Injection( name = "FIELD_TYPE", group = "CONTRACT" ) private String[] types = new String[ 0 ];
  @Injection( name = "FIELD_REQUIRED", group = "CONTRACT" ) private String[] required = new String[ 0 ];
  /** FAIL or WARN. */
  @Injection( name = "ON_MISSING" ) private String onMissing = "FAIL";
  /** FAIL, WARN or IGNORE. */
  @Injection( name = "ON_TYPE_CHANGE" ) private String onTypeChange = "FAIL";
  /** IGNORE, WARN, FAIL or DROP (remove the extra fields from the stream). */
  @Injection( name = "ON_EXTRA" ) private String onExtra = "WARN";

  @Override
  public void setDefault() {
    names = types = required = new String[ 0 ];
    onMissing = "FAIL";
    onTypeChange = "FAIL";
    onExtra = "WARN";
  }

  @Override
  public Object clone() {
    SchemaDriftGuardMeta copy = (SchemaDriftGuardMeta) super.clone();
    copy.names = names.clone();
    copy.types = types.clone();
    copy.required = required.clone();
    return copy;
  }

  static Action action( String configured, Action fallback ) {
    try {
      return configured == null || configured.trim().isEmpty() ? fallback
        : Action.valueOf( configured.trim().toUpperCase( Locale.ROOT ) );
    } catch ( IllegalArgumentException e ) {
      return null;
    }
  }

  /** One deviation from the contract. */
  public static final class Finding {
    public final Action action;
    public final String message;

    Finding( Action action, String message ) {
      this.action = action;
      this.message = message;
    }
  }

  /** Compares a layout with the contract. Field names match case-insensitively; types by PDI type name. */
  public List<Finding> compare( RowMetaInterface layout ) throws KettleException {
    Action missing = action( onMissing, Action.FAIL );
    Action typeChange = action( onTypeChange, Action.FAIL );
    Action extra = action( onExtra, Action.WARN );
    if ( missing == null || missing == Action.DROP || missing == Action.IGNORE || typeChange == null
      || typeChange == Action.DROP || extra == null ) {
      throw new KettleException( "Invalid drift actions: missing=" + onMissing + ", type change=" + onTypeChange
        + ", extra=" + onExtra );
    }
    List<Finding> findings = new ArrayList<>();
    List<String> contract = new ArrayList<>();
    for ( int i = 0; i < names.length; i++ ) {
      if ( Const.isEmpty( names[ i ] ) ) {
        continue;
      }
      String name = names[ i ].trim();
      contract.add( name.toLowerCase( Locale.ROOT ) );
      ValueMetaInterface actual = find( layout, name );
      boolean isRequired = i >= required.length || !"N".equalsIgnoreCase( Const.NVL( required[ i ], "Y" ).trim() );
      if ( actual == null ) {
        if ( isRequired ) {
          findings.add( new Finding( missing, "required field '" + name + "' is missing" ) );
        }
        continue;
      }
      String expected = i < types.length ? Const.NVL( types[ i ], "" ).trim() : "";
      if ( !expected.isEmpty() && !expected.equalsIgnoreCase( actual.getTypeDesc() ) && typeChange != Action.IGNORE ) {
        findings.add( new Finding( typeChange, "field '" + name + "' is " + actual.getTypeDesc() + ", expected "
          + expected ) );
      }
    }
    if ( extra != Action.IGNORE ) {
      for ( ValueMetaInterface v : layout.getValueMetaList() ) {
        if ( !contract.contains( v.getName().toLowerCase( Locale.ROOT ) ) ) {
          findings.add( new Finding( extra, "unexpected field '" + v.getName() + "' (" + v.getTypeDesc() + ")" ) );
        }
      }
    }
    return findings;
  }

  private static ValueMetaInterface find( RowMetaInterface layout, String name ) {
    for ( ValueMetaInterface v : layout.getValueMetaList() ) {
      if ( v.getName().equalsIgnoreCase( name ) ) {
        return v;
      }
    }
    return null;
  }

  /** True when unexpected fields are removed from the stream. */
  public boolean dropsExtras() {
    return action( onExtra, Action.WARN ) == Action.DROP;
  }

  /** Whether a field is part of the contract (case-insensitive). */
  public boolean inContract( String field ) {
    for ( String n : names ) {
      if ( n != null && n.trim().equalsIgnoreCase( field ) ) {
        return true;
      }
    }
    return false;
  }

  @Override
  public void getFields( RowMetaInterface row, String origin, RowMetaInterface[] info, StepMeta nextStep,
                         VariableSpace space, Repository repository, IMetaStore metaStore ) {
    if ( dropsExtras() ) {
      for ( int i = row.size() - 1; i >= 0; i-- ) {
        if ( !inContract( row.getValueMeta( i ).getName() ) ) {
          row.removeValueMeta( i );
        }
      }
    }
  }

  @Override
  public String getXML() {
    StringBuilder x = new StringBuilder();
    x.append( "    " ).append( XMLHandler.addTagValue( "on_missing", onMissing ) );
    x.append( "    " ).append( XMLHandler.addTagValue( "on_type_change", onTypeChange ) );
    x.append( "    " ).append( XMLHandler.addTagValue( "on_extra", onExtra ) );
    x.append( "    <contract>" ).append( Const.CR );
    for ( int i = 0; i < names.length; i++ ) {
      x.append( "      <field>" ).append( XMLHandler.addTagValue( "name", names[ i ], false ) )
        .append( XMLHandler.addTagValue( "type", types[ i ], false ) )
        .append( XMLHandler.addTagValue( "required", required[ i ], false ) ).append( "</field>" ).append( Const.CR );
    }
    x.append( "    </contract>" ).append( Const.CR );
    return x.toString();
  }

  @Override
  public void loadXML( Node stepnode, List<DatabaseMeta> databases, IMetaStore metaStore ) throws KettleXMLException {
    try {
      onMissing = Const.NVL( XMLHandler.getTagValue( stepnode, "on_missing" ), "FAIL" );
      onTypeChange = Const.NVL( XMLHandler.getTagValue( stepnode, "on_type_change" ), "FAIL" );
      onExtra = Const.NVL( XMLHandler.getTagValue( stepnode, "on_extra" ), "WARN" );
      Node c = XMLHandler.getSubNode( stepnode, "contract" );
      int n = XMLHandler.countNodes( c, "field" );
      names = new String[ n ];
      types = new String[ n ];
      required = new String[ n ];
      for ( int i = 0; i < n; i++ ) {
        Node f = XMLHandler.getSubNodeByNr( c, "field", i );
        names[ i ] = XMLHandler.getTagValue( f, "name" );
        types[ i ] = XMLHandler.getTagValue( f, "type" );
        required[ i ] = XMLHandler.getTagValue( f, "required" );
      }
    } catch ( Exception e ) {
      throw new KettleXMLException( "Unable to load the Schema Drift Guard step from XML", e );
    }
  }

  @Override
  public void saveRep( Repository rep, IMetaStore metaStore, ObjectId transId, ObjectId stepId ) throws KettleException {
    rep.saveStepAttribute( transId, stepId, "on_missing", onMissing );
    rep.saveStepAttribute( transId, stepId, "on_type_change", onTypeChange );
    rep.saveStepAttribute( transId, stepId, "on_extra", onExtra );
    for ( int i = 0; i < names.length; i++ ) {
      rep.saveStepAttribute( transId, stepId, i, "contract_name", names[ i ] );
      rep.saveStepAttribute( transId, stepId, i, "contract_type", types[ i ] );
      rep.saveStepAttribute( transId, stepId, i, "contract_required", required[ i ] );
    }
  }

  @Override
  public void readRep( Repository rep, IMetaStore metaStore, ObjectId stepId, List<DatabaseMeta> databases )
    throws KettleException {
    onMissing = Const.NVL( rep.getStepAttributeString( stepId, "on_missing" ), "FAIL" );
    onTypeChange = Const.NVL( rep.getStepAttributeString( stepId, "on_type_change" ), "FAIL" );
    onExtra = Const.NVL( rep.getStepAttributeString( stepId, "on_extra" ), "WARN" );
    int n = rep.countNrStepAttributes( stepId, "contract_name" );
    names = new String[ n ];
    types = new String[ n ];
    required = new String[ n ];
    for ( int i = 0; i < n; i++ ) {
      names[ i ] = rep.getStepAttributeString( stepId, i, "contract_name" );
      types[ i ] = rep.getStepAttributeString( stepId, i, "contract_type" );
      required[ i ] = rep.getStepAttributeString( stepId, i, "contract_required" );
    }
  }

  @Override
  public void check( List<CheckResultInterface> remarks, TransMeta transMeta, StepMeta stepMeta, RowMetaInterface prev,
                     String[] input, String[] output, RowMetaInterface info, VariableSpace space, Repository repository,
                     IMetaStore metaStore ) {
    if ( names.length == 0 ) {
      remarks.add( new CheckResult( CheckResultInterface.TYPE_RESULT_ERROR, "No contract fields are defined", stepMeta ) );
      return;
    }
    if ( prev != null && !prev.isEmpty() ) {
      try {
        for ( Finding f : compare( prev ) ) {
          remarks.add( new CheckResult( f.action == Action.FAIL ? CheckResultInterface.TYPE_RESULT_ERROR
            : CheckResultInterface.TYPE_RESULT_WARNING, "Schema drift: " + f.message, stepMeta ) );
        }
      } catch ( KettleException e ) {
        remarks.add( new CheckResult( CheckResultInterface.TYPE_RESULT_ERROR, e.getSuperMessage(), stepMeta ) );
      }
    }
  }

  @Override
  public StepInterface getStep( StepMeta stepMeta, StepDataInterface data, int copyNr, TransMeta transMeta, Trans trans ) {
    return new SchemaDriftGuard( stepMeta, data, copyNr, transMeta, trans );
  }

  @Override
  public StepDataInterface getStepData() {
    return new SchemaDriftGuardData();
  }

  @Override
  public String getDialogClassName() {
    return "com.crosswalkdata.di.ui.trans.steps.schemadrift.SchemaDriftGuardDialog";
  }

  public String[] getNames() { return names; }
  public String[] getTypes() { return types; }
  public String[] getRequired() { return required; }
  public void setContract( String[] names, String[] types, String[] required ) {
    this.names = names;
    this.types = types;
    this.required = required;
  }
  public String getOnMissing() { return onMissing; }
  public void setOnMissing( String v ) { onMissing = v; }
  public String getOnTypeChange() { return onTypeChange; }
  public void setOnTypeChange( String v ) { onTypeChange = v; }
  public String getOnExtra() { return onExtra; }
  public void setOnExtra( String v ) { onExtra = v; }
}

package com.crosswalkdata.di.trans.steps.dataquality;

import com.crosswalkdata.di.trans.steps.dqrules.DataQualityRules;
import com.crosswalkdata.di.trans.steps.dqrules.DataQualityRulesData;
import com.crosswalkdata.di.trans.steps.dqrules.DataQualityRulesMeta;
import com.crosswalkdata.di.trans.steps.schemadrift.SchemaDriftGuard;
import com.crosswalkdata.di.trans.steps.schemadrift.SchemaDriftGuardData;
import com.crosswalkdata.di.trans.steps.schemadrift.SchemaDriftGuardMeta;

import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;
import org.pentaho.di.core.KettleEnvironment;
import org.pentaho.di.core.exception.KettleException;
import org.pentaho.di.trans.Trans;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;

import java.io.File;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PluginLicenseTest {

  @BeforeClass
  public static void initKettle() throws Exception {
    KettleEnvironment.init( false );
  }

  @After
  public void restore() {
    PluginLicenseTestSupport.reset();
    System.clearProperty( "helix.license.file" );
  }

  @Test
  public void deniedDataQualityRulesFailsInitialization() {
    PluginLicenseTestSupport.deny( "Plugin not purchased" );
    DataQualityRulesMeta meta = new DataQualityRulesMeta();
    meta.setDefault();
    DataQualityRulesData data = new DataQualityRulesData();
    TransMeta transMeta = new TransMeta();
    StepMeta stepMeta = new StepMeta( "step", meta );
    transMeta.addStep( stepMeta );
    DataQualityRules s = new DataQualityRules( stepMeta, data, 0, transMeta, new Trans( transMeta ) );
    assertFalse( s.init( meta, data ) );
    assertEquals( 1, s.getErrors() );
  }

  @Test
  public void deniedSchemaDriftGuardFailsInitialization() {
    PluginLicenseTestSupport.deny( "Plugin not purchased" );
    SchemaDriftGuardMeta meta = new SchemaDriftGuardMeta();
    meta.setDefault();
    SchemaDriftGuardData data = new SchemaDriftGuardData();
    TransMeta transMeta = new TransMeta();
    StepMeta stepMeta = new StepMeta( "step", meta );
    transMeta.addStep( stepMeta );
    SchemaDriftGuard s = new SchemaDriftGuard( stepMeta, data, 0, transMeta, new Trans( transMeta ) );
    assertFalse( s.init( meta, data ) );
    assertEquals( 1, s.getErrors() );
  }

  @Test
  public void denialNamesThePluginAndTheEntitlement() {
    PluginLicenseTestSupport.deny( "ENTITLEMENT_MISSING" );
    try {
      PluginLicense.require( "step" );
    } catch ( KettleException e ) {
      assertTrue( e.getMessage(), e.getMessage().contains( "plugin.data-quality" ) && e.getMessage().contains( "Data Quality" ) );
      return;
    }
    throw new AssertionError( "expected a denial" );
  }

  @Test
  public void pdiWithoutTheRuntimeIsRefused() {
    PluginLicenseTestSupport.missingRuntime();
    try {
      PluginLicense.require( "step" );
    } catch ( KettleException e ) {
      assertTrue( e.getMessage().contains( "does not include plugin licensing" ) );
      return;
    }
    throw new AssertionError( "expected a refusal" );
  }

  @Test
  public void realRuntimeDeniesWithoutALicense() throws Exception {
    File none = File.createTempFile( "no-license", "" );
    none.delete();
    System.setProperty( "helix.license.file", none.getPath() );
    try {
      PluginLicense.require( "step" );
    } catch ( KettleException e ) {
      assertTrue( e.getMessage().contains( "cannot run" ) );
      return;
    }
    throw new AssertionError( "expected a denial" );
  }
}

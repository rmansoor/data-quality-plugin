package com.crosswalkdata.di.ui.trans.steps.dqrules;

import com.crosswalkdata.di.trans.steps.dqrules.DataQualityRulesMeta;
import com.crosswalkdata.di.trans.steps.dqrules.QualityRule;
import com.crosswalkdata.di.trans.steps.dqrules.RuleChecker;
import com.crosswalkdata.di.ui.trans.steps.dataquality.FormRows;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.ModifyListener;
import org.eclipse.swt.events.ShellAdapter;
import org.eclipse.swt.events.ShellEvent;
import org.eclipse.swt.layout.FormAttachment;
import org.eclipse.swt.layout.FormData;
import org.eclipse.swt.layout.FormLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.Text;
import org.pentaho.di.core.Const;
import org.pentaho.di.core.exception.KettleException;
import org.pentaho.di.core.row.RowMetaInterface;
import org.pentaho.di.i18n.BaseMessages;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.BaseStepMeta;
import org.pentaho.di.trans.step.StepDialogInterface;
import org.pentaho.di.ui.core.widget.ColumnInfo;
import org.pentaho.di.ui.core.widget.TableView;
import org.pentaho.di.ui.core.widget.TextVar;
import org.pentaho.di.ui.trans.step.BaseStepDialog;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Settings dialog of the "Data Quality Rules" step. */
public class DataQualityRulesDialog extends BaseStepDialog implements StepDialogInterface {

  private static final Class<?> PKG = DataQualityRulesMeta.class;
  private final DataQualityRulesMeta input;
  private TextVar wStatus;
  private TextVar wFailed;
  private TextVar wMax;
  private TableView wRules;
  private ColumnInfo fieldColumn;

  public DataQualityRulesDialog( Shell parent, Object in, TransMeta transMeta, String stepname ) {
    super( parent, (BaseStepMeta) in, transMeta, stepname );
    input = (DataQualityRulesMeta) in;
  }

  private static String msg( String key ) {
    return BaseMessages.getString( PKG, key );
  }

  @Override
  public String open() {
    Shell parent = getParent();
    Display display = parent.getDisplay();
    shell = new Shell( parent, SWT.DIALOG_TRIM | SWT.RESIZE | SWT.MIN | SWT.MAX );
    props.setLook( shell );
    setShellImage( shell, input );
    ModifyListener lsMod = e -> input.setChanged();
    changed = input.hasChanged();
    FormLayout layout = new FormLayout();
    layout.marginWidth = Const.FORM_MARGIN;
    layout.marginHeight = Const.FORM_MARGIN;
    shell.setLayout( layout );
    shell.setText( msg( "DataQualityRulesDialog.Shell.Title" ) );
    int margin = Const.MARGIN;

    FormRows rows = new FormRows( shell, props, null );
    wStepname = rows.row( msg( "System.Label.StepName" ), new Text( shell, SWT.SINGLE | SWT.LEFT | SWT.BORDER ) );
    wStepname.setText( stepname );
    wStatus = rows.row( msg( "DataQualityRulesDialog.StatusField.Label" ), new TextVar( transMeta, shell, SWT.SINGLE | SWT.BORDER ) );
    wFailed = rows.row( msg( "DataQualityRulesDialog.FailedRulesField.Label" ), new TextVar( transMeta, shell, SWT.SINGLE | SWT.BORDER ) );
    wMax = rows.row( msg( "DataQualityRulesDialog.MaxFailed.Label" ), new TextVar( transMeta, shell, SWT.SINGLE | SWT.BORDER ) );
    for ( Text t : new Text[] { wStepname } ) {
      t.addModifyListener( lsMod );
    }
    wStatus.addModifyListener( lsMod );
    wFailed.addModifyListener( lsMod );
    wMax.addModifyListener( lsMod );

    wOK = new Button( shell, SWT.PUSH );
    wOK.setText( msg( "System.Button.OK" ) );
    wCancel = new Button( shell, SWT.PUSH );
    wCancel.setText( msg( "System.Button.Cancel" ) );
    setButtonPositions( new Button[] { wOK, wCancel }, margin, null );
    org.eclipse.swt.widgets.Control wLicense = com.crosswalkdata.di.trans.steps.dataquality.LicenseBanner.above( shell, wOK, margin );

    Label wHelp = new Label( shell, SWT.LEFT | SWT.WRAP );
    wHelp.setText( msg( "DataQualityRulesDialog.Help" ) );
    props.setLook( wHelp );
    FormData fdHelp = new FormData();
    fdHelp.left = new FormAttachment( 0, 0 );
    fdHelp.right = new FormAttachment( 100, 0 );
    fdHelp.bottom = new FormAttachment( wLicense, -margin * 2 );
    wHelp.setLayoutData( fdHelp );

    Label wl = new Label( shell, SWT.LEFT );
    wl.setText( msg( "DataQualityRulesDialog.Rules.Label" ) );
    props.setLook( wl );
    FormData fdl = new FormData();
    fdl.left = new FormAttachment( 0, 0 );
    fdl.top = new FormAttachment( rows.last(), margin * 2 );
    wl.setLayoutData( fdl );
    fieldColumn = new ColumnInfo( msg( "DataQualityRulesDialog.Rules.Field" ), ColumnInfo.COLUMN_TYPE_CCOMBO, new String[] { "" }, false );
    ColumnInfo[] columns = {
      new ColumnInfo( msg( "DataQualityRulesDialog.Rules.Name" ), ColumnInfo.COLUMN_TYPE_TEXT, false ),
      fieldColumn,
      new ColumnInfo( msg( "DataQualityRulesDialog.Rules.Check" ), ColumnInfo.COLUMN_TYPE_CCOMBO, RuleChecker.checkCodes(), true ),
      new ColumnInfo( msg( "DataQualityRulesDialog.Rules.Parameter1" ), ColumnInfo.COLUMN_TYPE_TEXT, false ),
      new ColumnInfo( msg( "DataQualityRulesDialog.Rules.Parameter2" ), ColumnInfo.COLUMN_TYPE_TEXT, false ),
      new ColumnInfo( msg( "DataQualityRulesDialog.Rules.Severity" ), ColumnInfo.COLUMN_TYPE_CCOMBO, new String[] { "ERROR", "WARNING" }, true ) };
    wRules = new TableView( transMeta, shell, SWT.BORDER | SWT.FULL_SELECTION | SWT.MULTI, columns, input.getRules().length, lsMod, props );
    FormData fd = new FormData();
    fd.left = new FormAttachment( 0, 0 );
    fd.right = new FormAttachment( 100, 0 );
    fd.top = new FormAttachment( wl, margin );
    fd.bottom = new FormAttachment( wHelp, -margin );
    wRules.setLayoutData( fd );

    try {
      RowMetaInterface prev = transMeta.getPrevStepFields( stepname );
      String[] names = prev == null ? new String[ 0 ] : prev.getFieldNames();
      Arrays.sort( names, String.CASE_INSENSITIVE_ORDER );
      fieldColumn.setComboValues( names );
    } catch ( KettleException e ) {
      logError( "Unable to read the incoming fields", e );
    }

    wOK.addListener( SWT.Selection, e -> ok() );
    wCancel.addListener( SWT.Selection, e -> cancel() );
    shell.addShellListener( new ShellAdapter() {
      @Override
      public void shellClosed( ShellEvent e ) {
        cancel();
      }
    } );

    wStepname.selectAll();
    wStatus.setText( Const.NVL( input.getStatusField(), "" ) );
    wFailed.setText( Const.NVL( input.getFailedRulesField(), "" ) );
    wMax.setText( Const.NVL( input.getMaxFailedPercent(), "" ) );
    wRules.removeAll();
    for ( QualityRule r : input.getRules() ) {
      wRules.add( Const.NVL( r.getName(), "" ), Const.NVL( r.getField(), "" ), Const.NVL( r.getCheck(), "" ),
        Const.NVL( r.getParameter1(), "" ), Const.NVL( r.getParameter2(), "" ), Const.NVL( r.getSeverity(), "ERROR" ) );
    }
    wRules.removeEmptyRows();
    wRules.setRowNums();
    wRules.optWidth( true );
    setSize();
    input.setChanged( changed );
    shell.open();
    while ( !shell.isDisposed() ) {
      if ( !display.readAndDispatch() ) {
        display.sleep();
      }
    }
    return stepname;
  }

  private void ok() {
    if ( Const.isEmpty( wStepname.getText() ) ) {
      return;
    }
    stepname = wStepname.getText();
    input.setStatusField( wStatus.getText() );
    input.setFailedRulesField( wFailed.getText() );
    input.setMaxFailedPercent( wMax.getText() );
    List<QualityRule> rules = new ArrayList<>();
    for ( int i = 0; i < wRules.nrNonEmpty(); i++ ) {
      TableItem t = wRules.getNonEmpty( i );
      rules.add( new QualityRule( t.getText( 1 ), t.getText( 2 ), t.getText( 3 ), t.getText( 4 ), t.getText( 5 ), t.getText( 6 ) ) );
    }
    input.setRules( rules.toArray( new QualityRule[ 0 ] ) );
    input.setChanged();
    dispose();
  }

  private void cancel() {
    stepname = null;
    input.setChanged( changed );
    dispose();
  }
}

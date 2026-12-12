package com.crosswalkdata.di.ui.trans.steps.schemadrift;

import com.crosswalkdata.di.trans.steps.schemadrift.SchemaDriftGuardMeta;
import com.crosswalkdata.di.ui.trans.steps.dataquality.FormRows;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.CCombo;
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
import org.pentaho.di.core.row.value.ValueMetaFactory;
import org.pentaho.di.i18n.BaseMessages;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.BaseStepMeta;
import org.pentaho.di.trans.step.StepDialogInterface;
import org.pentaho.di.ui.core.dialog.ErrorDialog;
import org.pentaho.di.ui.core.widget.ColumnInfo;
import org.pentaho.di.ui.core.widget.TableView;
import org.pentaho.di.ui.trans.step.BaseStepDialog;

import java.util.ArrayList;
import java.util.List;

/** Settings dialog of the "Schema Drift Guard" step. */
public class SchemaDriftGuardDialog extends BaseStepDialog implements StepDialogInterface {

  private static final Class<?> PKG = SchemaDriftGuardMeta.class;
  private final SchemaDriftGuardMeta input;
  private CCombo wMissing;
  private CCombo wType;
  private CCombo wExtra;
  private TableView wContract;

  public SchemaDriftGuardDialog( Shell parent, Object in, TransMeta transMeta, String stepname ) {
    super( parent, (BaseStepMeta) in, transMeta, stepname );
    input = (SchemaDriftGuardMeta) in;
  }

  private static String msg( String key ) {
    return BaseMessages.getString( PKG, key );
  }

  private CCombo combo( FormRows rows, String label, String[] items ) {
    CCombo c = rows.row( msg( label ), new CCombo( shell, SWT.BORDER | SWT.READ_ONLY ) );
    c.setItems( items );
    c.addModifyListener( e -> input.setChanged() );
    return c;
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
    shell.setText( msg( "SchemaDriftGuardDialog.Shell.Title" ) );
    int margin = Const.MARGIN;

    FormRows rows = new FormRows( shell, props, null );
    wStepname = rows.row( msg( "System.Label.StepName" ), new Text( shell, SWT.SINGLE | SWT.LEFT | SWT.BORDER ) );
    wStepname.setText( stepname );
    wStepname.addModifyListener( lsMod );
    wMissing = combo( rows, "SchemaDriftGuardDialog.OnMissing.Label", new String[] { "FAIL", "WARN" } );
    wType = combo( rows, "SchemaDriftGuardDialog.OnTypeChange.Label", new String[] { "FAIL", "WARN", "IGNORE" } );
    wExtra = combo( rows, "SchemaDriftGuardDialog.OnExtra.Label", new String[] { "IGNORE", "WARN", "FAIL", "DROP" } );

    wOK = new Button( shell, SWT.PUSH );
    wOK.setText( msg( "System.Button.OK" ) );
    wGet = new Button( shell, SWT.PUSH );
    wGet.setText( msg( "System.Button.GetFields" ) );
    wCancel = new Button( shell, SWT.PUSH );
    wCancel.setText( msg( "System.Button.Cancel" ) );
    setButtonPositions( new Button[] { wOK, wGet, wCancel }, margin, null );
    org.eclipse.swt.widgets.Control wLicense = com.crosswalkdata.di.trans.steps.dataquality.LicenseBanner.above( shell, wOK, margin );

    Label wl = new Label( shell, SWT.LEFT );
    wl.setText( msg( "SchemaDriftGuardDialog.Contract.Label" ) );
    props.setLook( wl );
    FormData fdl = new FormData();
    fdl.left = new FormAttachment( 0, 0 );
    fdl.top = new FormAttachment( rows.last(), margin * 2 );
    wl.setLayoutData( fdl );
    String[] typeNames = ValueMetaFactory.getValueMetaNames();
    String[] typesWithAny = new String[ typeNames.length + 1 ];
    typesWithAny[ 0 ] = "";
    System.arraycopy( typeNames, 0, typesWithAny, 1, typeNames.length );
    ColumnInfo[] columns = {
      new ColumnInfo( msg( "SchemaDriftGuardDialog.Contract.Name" ), ColumnInfo.COLUMN_TYPE_TEXT, false ),
      new ColumnInfo( msg( "SchemaDriftGuardDialog.Contract.Type" ), ColumnInfo.COLUMN_TYPE_CCOMBO, typesWithAny, true ),
      new ColumnInfo( msg( "SchemaDriftGuardDialog.Contract.Required" ), ColumnInfo.COLUMN_TYPE_CCOMBO, new String[] { "Y", "N" }, true ) };
    wContract = new TableView( transMeta, shell, SWT.BORDER | SWT.FULL_SELECTION | SWT.MULTI, columns,
      input.getNames().length, lsMod, props );
    FormData fd = new FormData();
    fd.left = new FormAttachment( 0, 0 );
    fd.right = new FormAttachment( 100, 0 );
    fd.top = new FormAttachment( wl, margin );
    fd.bottom = new FormAttachment( wLicense, -margin * 2 );
    wContract.setLayoutData( fd );

    wOK.addListener( SWT.Selection, e -> ok() );
    wGet.addListener( SWT.Selection, e -> getFields() );
    wCancel.addListener( SWT.Selection, e -> cancel() );
    shell.addShellListener( new ShellAdapter() {
      @Override
      public void shellClosed( ShellEvent e ) {
        cancel();
      }
    } );

    wStepname.selectAll();
    wMissing.setText( Const.NVL( input.getOnMissing(), "FAIL" ) );
    wType.setText( Const.NVL( input.getOnTypeChange(), "FAIL" ) );
    wExtra.setText( Const.NVL( input.getOnExtra(), "WARN" ) );
    wContract.removeAll();
    for ( int i = 0; i < input.getNames().length; i++ ) {
      wContract.add( Const.NVL( input.getNames()[ i ], "" ), Const.NVL( input.getTypes()[ i ], "" ),
        Const.NVL( input.getRequired()[ i ], "Y" ) );
    }
    wContract.removeEmptyRows();
    wContract.setRowNums();
    wContract.optWidth( true );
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

  /** Captures the current incoming layout as the contract (every field required, with its current type). */
  private void getFields() {
    try {
      RowMetaInterface prev = transMeta.getPrevStepFields( stepname );
      if ( prev == null ) {
        return;
      }
      wContract.removeAll();
      for ( int i = 0; i < prev.size(); i++ ) {
        wContract.add( prev.getValueMeta( i ).getName(), prev.getValueMeta( i ).getTypeDesc(), "Y" );
      }
      wContract.removeEmptyRows();
      wContract.setRowNums();
      wContract.optWidth( true );
      input.setChanged();
    } catch ( KettleException e ) {
      new ErrorDialog( shell, msg( "SchemaDriftGuardDialog.Shell.Title" ), e.getMessage(), e );
    }
  }

  private void ok() {
    if ( Const.isEmpty( wStepname.getText() ) ) {
      return;
    }
    stepname = wStepname.getText();
    input.setOnMissing( wMissing.getText() );
    input.setOnTypeChange( wType.getText() );
    input.setOnExtra( wExtra.getText() );
    List<String> n = new ArrayList<>();
    List<String> t = new ArrayList<>();
    List<String> r = new ArrayList<>();
    for ( int i = 0; i < wContract.nrNonEmpty(); i++ ) {
      TableItem item = wContract.getNonEmpty( i );
      n.add( item.getText( 1 ) );
      t.add( item.getText( 2 ) );
      r.add( item.getText( 3 ) );
    }
    input.setContract( n.toArray( new String[ 0 ] ), t.toArray( new String[ 0 ] ), r.toArray( new String[ 0 ] ) );
    input.setChanged();
    dispose();
  }

  private void cancel() {
    stepname = null;
    input.setChanged( changed );
    dispose();
  }
}

package com.phantom.p2cx;
import android.app.*;
import android.content.*;
import android.os.Bundle;
import android.view.*;
import android.graphics.Typeface;
import android.widget.*;

public final class MainActivity extends Activity {
 private TextView connectionStatus, accessStatus, requiredVersion;
 private TextView greeting, connectionMark, lookupMessage;
 private Button galleryButton, retry, scopesButton, nameSubmit, lookupRetry;
 private Switch moduleSwitch;
 private Dialog onboardingDialog, welcomeDialog;
 private boolean started, namingDialog;
 private String draftName="";
 private LinearLayout usage, settingsPanel, updateGate;
 private android.net.ConnectivityManager connectivity;
 private android.net.ConnectivityManager.NetworkCallback networkCallback;
 private Dialog networkDialog;
 private boolean networkNoticeShown, returningFromNetworkSettings;
 private final Runnable accessChanged=this::renderAccess;
 private final Runnable updateConnection=()->{if(connectionStatus!=null)connectionStatus.setText(ModuleSettings.shared(this)?"✓ LSPosed พร้อมใช้งาน":"เปิดโมดูลใน LSPosed แล้วเปิดแอปอีกครั้ง");};
 @Override protected void onStart(){super.onStart();started=true;ModuleSettings.observe(updateConnection);ModuleSettings.sync(this);RemoteAccess.observe(accessChanged);RemoteAccess.check(this,null);watchNetworkAccess();}
 @Override protected void onResume(){super.onResume();if(returningFromNetworkSettings){returningFromNetworkSettings=false;if(RemoteAccess.named(this))RemoteAccess.check(this,success->renderAccess());}}
 @Override protected void onStop(){
  started=false;closeOnboarding();if(welcomeDialog!=null){welcomeDialog.dismiss();welcomeDialog=null;}
  if(networkCallback!=null){connectivity.unregisterNetworkCallback(networkCallback);networkCallback=null;}
  if(networkDialog!=null){networkDialog.dismiss();networkDialog=null;}
  networkNoticeShown=false;RemoteAccess.unobserve(accessChanged);ModuleSettings.unobserve(updateConnection);super.onStop();
 }
 private void watchNetworkAccess(){
  connectivity=getSystemService(android.net.ConnectivityManager.class);
  networkCallback=new android.net.ConnectivityManager.NetworkCallback(){
   @Override public void onBlockedStatusChanged(android.net.Network network,boolean blocked){runOnUiThread(()->{
    if(networkCallback!=this||isFinishing()||isDestroyed())return;
    if(blocked)showNetworkNotice();else if(networkDialog!=null){networkDialog.dismiss();networkDialog=null;}
   });}
  };connectivity.registerDefaultNetworkCallback(networkCallback);
 }
 private void showNetworkNotice(){
  if(networkNoticeShown)return;networkNoticeShown=true;
  networkDialog=Dialogs.notice(this,"อนุญาตการเชื่อมต่อ","เปิดการใช้อินเทอร์เน็ตให้ P2C_X เพื่อเชื่อมต่อระบบ\n\nการตั้งค่าแอป → การใช้อินเทอร์เน็ต → Allow network access",android.R.drawable.ic_menu_manage,"ภายหลัง","เปิดการตั้งค่า",()->{
   Intent intent=new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName()));
   try{startActivity(intent);returningFromNetworkSettings=true;}catch(ActivityNotFoundException e){Toast.makeText(this,"กรุณาเปิดข้อมูลแอป P2C_X ในการตั้งค่าเครื่อง",Toast.LENGTH_LONG).show();}
  });
 }
 @Override public void onCreate(Bundle saved){
  super.onCreate(saved);if(saved!=null)draftName=saved.getString("draft_name","");ModuleSettings.initialize(this);
  LinearLayout root=Ui.root(this),content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setPadding(0,Ui.dp(this,12),0,Ui.dp(this,20));
  ScrollView scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
  LinearLayout header=Ui.row(this);header.setPadding(0,Ui.dp(this,8),0,Ui.dp(this,18));content.addView(header);
  ImageView icon=new ImageView(this);icon.setImageResource(R.mipmap.ic_launcher);header.addView(icon,new LinearLayout.LayoutParams(Ui.dp(this,48),Ui.dp(this,48)));Ui.space(header,12);
  LinearLayout heading=new LinearLayout(this);heading.setOrientation(LinearLayout.VERTICAL);header.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
  TextView title=Ui.text(this,ModuleIdentity.label(),25);title.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));heading.addView(title);
  TextView subtitle=Ui.text(this,"เลือกภาพได้ในจังหวะของคุณ",13);subtitle.setTextColor(Ui.MUTED);heading.addView(subtitle);
  LinearLayout account=section(content,"สวัสดีเพื่อนใหม่ 👋");greeting=(TextView)account.getChildAt(0);greeting.setTextSize(22);
  TextView hello=Ui.text(this,"ดีใจที่ได้เจอกัน",13);hello.setTextColor(Ui.MUTED);item(account,hello);
  LinearLayout statusRow=Ui.row(this);accessStatus=Ui.text(this,"",14);statusRow.addView(accessStatus,new LinearLayout.LayoutParams(0,-2,1));
  connectionMark=Ui.text(this,"✓",20);connectionMark.setTextColor(0xff359b57);connectionMark.setContentDescription("เชื่อมต่อระบบแล้ว");statusRow.addView(connectionMark);item(account,statusRow);
  retry=Ui.button(this,"ลองเชื่อมต่ออีกครั้ง");retry.setOnClickListener(v->RemoteAccess.check(this,success->{if(!isDestroyed())renderAccess();}));item(account,retry);
  usage=section(content,"สถานะและการใช้งาน");
  connectionStatus=Ui.text(this,"",13);connectionStatus.setTextColor(Ui.ACCENT);item(usage,connectionStatus);
  moduleSwitch=toggle("เลือกภาพแทนกล้อง",ModuleSettings.enabled(this));moduleSwitch.setOnCheckedChangeListener((v,on)->ModuleSettings.setEnabled(this,on));item(usage,moduleSwitch);
  galleryButton=Ui.button(this,"เปิดแกลเลอรี่",true);galleryButton.setOnClickListener(v->{Intent i=new Intent(this,GalleryActivity.class);i.putExtra("standalone",true);startActivity(i);});item(usage,galleryButton);
  LinearLayout apps=section(content,"แอปที่ใช้งาน");
  TextView appsHint=Ui.text(this,"จัดการ scope และวิธีส่งภาพของแต่ละแอป",13);appsHint.setTextColor(Ui.MUTED);item(apps,appsHint);
  scopesButton=Ui.button(this,"จัดการแอป",true);scopesButton.setOnClickListener(v->startActivity(new Intent(this,ScopeActivity.class)));item(apps,scopesButton);
  updateGate=section(content,"กรุณาอัปเดตเพื่อใช้งาน");
  TextView explanation=Ui.text(this,"อัปเดตแอปก่อนเริ่มใช้งานกันนะ",14);explanation.setTextColor(Ui.MUTED);item(updateGate,explanation);
  requiredVersion=Ui.text(this,"",15);item(updateGate,requiredVersion);
  Button update=Ui.button(this,"ดาวน์โหลดอัปเดต",true);update.setOnClickListener(v->openUpdates());item(updateGate,update);
  settingsPanel=section(content,"การตั้งค่า");Switch boot=toggle("เปิดใช้เมื่อเปิดเครื่อง",ModuleSettings.startOnBoot(this));boot.setOnCheckedChangeListener((v,on)->ModuleSettings.setStartOnBoot(this,on));item(settingsPanel,boot);
  Button support=Ui.button(this,"ช่วยเหลือการเชื่อมต่อ");support.setOnClickListener(v->connectionHelp());item(settingsPanel,support);
  Button help=Ui.button(this,"คู่มือการใช้งาน");help.setOnClickListener(v->Dialogs.notice(this,"เริ่มใช้งาน P2C_X","1. เปิดโมดูลใน LSPosed\n2. เข้า ‘จัดการแอป’ เพื่อเพิ่ม scope และเลือกวิธีส่งภาพ\n3. บังคับหยุดแอปแล้วเปิดใหม่หลังเพิ่ม scope\n\nเลือกวิธีให้ตรงกับระบบกล้องของแอป ค่าจะจดจำแยกแต่ละแอป",android.R.drawable.ic_menu_info_details,"ปิด",null,null));item(settingsPanel,help);
  if(BuildConfig.CAPTURE_CONTRACTS){
   LinearLayout beta=section(content,"เครื่องมือเพิ่มเติม");
   TextView note=Ui.text(this,BuildConfig.BETA_CHANNEL?"ข้อมูลแยกจากตัวหลัก • เปิดโมดูลเพียงตัวเดียวต่อแอป":"สำรองการตั้งค่าและดูประวัติการส่งภาพ",12);note.setTextColor(Ui.MUTED);item(beta,note);
   Button diagnostics=Ui.button(this,"ประวัติการส่งภาพ");diagnostics.setOnClickListener(v->Dialogs.notice(this,"การทำงานล่าสุด",RouteDiagnostics.display(this),android.R.drawable.ic_menu_info_details,"ปิด",null,null));item(beta,diagnostics);
   LinearLayout tools=Ui.row(this);Button backup=Ui.button(this,"สำรองการตั้งค่า");backup.setOnClickListener(v->backupMenu());tools.addView(backup,new LinearLayout.LayoutParams(0,-2,1));Ui.space(tools,8);
   if(BuildConfig.BETA_CHANNEL){Button rollback=Ui.button(this,"กลับตัวหลัก");rollback.setOnClickListener(v->BetaSupport.rollback(this));tools.addView(rollback,new LinearLayout.LayoutParams(0,-2,1));}item(beta,tools);
  }
  LinearLayout about=section(content,"เวอร์ชัน "+BuildConfig.VERSION_NAME+"  ·  "+(BuildConfig.BETA_CHANNEL?"Beta":"Stable"));Button updates=Ui.button(this,BuildConfig.BETA_CHANNEL?"ข้อมูล Beta และการกลับตัวเดิม  ›":"ตรวจสอบอัปเดต  ›");updates.setOnClickListener(v->openUpdates());item(about,updates);
  updateConnection.run();renderAccess();
 }
 private void openUpdates(){startActivity(new Intent(this,UpdateActivity.class));}
 private void backupMenu(){
  Dialogs menu=new Dialogs(this,"สำรองการตั้งค่า",android.R.drawable.ic_menu_save);menu.message("รวมวิธีส่งภาพ ค่าปรับภาพ และตำแหน่งอัลบั้ม ไม่รวมรูปภาพหรือข้อมูลการเชื่อมต่อ\nไฟล์นี้ใช้กับรุ่นที่รองรับการนำเข้าเท่านั้น ตัวเดิมยังเก็บข้อมูลเดิมไว้โดยไม่ต้องนำเข้า");
  Button save=Ui.button(this,"บันทึกไฟล์สำรอง",true);save.setOnClickListener(v->{menu.dialog.dismiss();startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE,"P2C_X-settings-"+System.currentTimeMillis()+".json"),5210);});menu.add(save,16);
  Button load=Ui.button(this,"นำเข้าจากไฟล์สำรอง");load.setOnClickListener(v->{menu.dialog.dismiss();Dialogs.notice(this,"นำเข้าการตั้งค่า","จะรวมค่าจากไฟล์เข้ากับค่าปัจจุบัน และเก็บสำรองก่อนนำเข้าไว้ในแอป\nข้อมูลการเชื่อมต่อของเครื่องยังเหมือนเดิม",android.R.drawable.ic_menu_upload,"ยกเลิก","เลือกไฟล์",()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json"),5211));});menu.add(load,10);
  Button recover=Ui.button(this,"คืนค่าก่อนนำเข้าครั้งล่าสุด");recover.setOnClickListener(v->{menu.dialog.dismiss();Dialogs.notice(this,"คืนค่าการตั้งค่า","คืนค่าที่มีในสำรองก่อนนำเข้าครั้งล่าสุด โดยเก็บประวัติอัลบั้มที่เพิ่มใหม่ไว้",android.R.drawable.ic_menu_revert,"ยกเลิก","คืนค่า",()->new Thread(()->{try{byte[] bytes=java.nio.file.Files.readAllBytes(new java.io.File(getFilesDir(),"settings-before-import.json").toPath());SettingsBackup.restore(this,bytes);backupResult("คืนค่าแล้ว");}catch(Exception e){backupResult("ไม่มีสำรองที่ใช้คืนค่าได้");}},"P2CX-restore").start());});menu.add(recover,10);menu.actions("ปิด",null,null);menu.show();
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);if((request!=5210&&request!=5211)||result!=RESULT_OK||data==null||data.getData()==null)return;
  android.net.Uri uri=data.getData();new Thread(()->{try{if(request==5210){byte[] bytes=SettingsBackup.export(this);try(java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new java.io.IOException();out.write(bytes);}backupResult("บันทึกไฟล์สำรองแล้ว");}else{byte[] bytes=SettingsBackup.read(getContentResolver().openInputStream(uri));SettingsBackup.restore(this,bytes);backupResult("นำเข้าการตั้งค่าแล้ว");}}catch(Exception e){backupResult("สำรอง/นำเข้าไม่สำเร็จ: "+e.getClass().getSimpleName());}},"P2CX-settings-backup").start();
 }
 private void backupResult(String message){runOnUiThread(()->{if(!isDestroyed()){renderAccess();Toast.makeText(this,message,Toast.LENGTH_LONG).show();}});}
 private Switch toggle(String title,boolean checked){Switch view=new Switch(this);view.setText(title);view.setTextSize(14);view.setTextColor(Ui.TEXT);view.setMinHeight(Ui.dp(this,48));view.setThumbTintList(new android.content.res.ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{Ui.ACCENT,Ui.MUTED}));view.setChecked(checked);return view;}
 private LinearLayout section(LinearLayout parent,String label){LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);int pad=Ui.dp(this,18);panel.setPadding(pad,pad,pad,pad);panel.setBackground(Ui.background(this,Ui.SURFACE,false));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=Ui.dp(this,16);parent.addView(panel,p);TextView title=Ui.text(this,label,16);title.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));panel.addView(title);return panel;}
 private void item(LinearLayout parent,View child){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=Ui.dp(this,10);parent.addView(child,p);}
 private void renderAccess(){
  if(accessStatus==null)return;
  boolean named=RemoteAccess.named(this),required=RemoteAccess.updateRequired(this),allowed=RemoteAccess.allowed(this);
  greeting.setText(named?"สวัสดี "+RemoteAccess.nickname(this)+" 👋":"สวัสดีเพื่อนใหม่ 👋");
  accessStatus.setText(RemoteAccess.status(this));accessStatus.setTextColor(Ui.MUTED);
  connectionMark.setVisibility(RemoteAccess.connected(this)?View.VISIBLE:View.GONE);
  retry.setEnabled(RemoteAccess.configured()&&!RemoteAccess.checking());retry.setText(RemoteAccess.checking()?"กำลังเชื่อมต่อ…":"ลองเชื่อมต่ออีกครั้ง");
  galleryButton.setEnabled(allowed);scopesButton.setEnabled(allowed);moduleSwitch.setEnabled(allowed);
  updateGate.setVisibility(required?View.VISIBLE:View.GONE);usage.setVisibility(required?View.GONE:View.VISIBLE);settingsPanel.setVisibility(required?View.GONE:View.VISIBLE);
  requiredVersion.setText("รุ่นของคุณ  "+BuildConfig.VERSION_NAME+"\nรุ่นที่ต้องใช้  "+RemoteAccess.minimumVersion(this));
  if(started)ensureGreeting();
 }
 private void ensureGreeting(){
  if(isFinishing()||isDestroyed())return;
  if(RemoteAccess.named(this)){
   closeOnboarding();
   if(RemoteAccess.prefs(this).getBoolean("restored_name_notice",false)&&welcomeDialog==null){
    Dialogs welcome=new Dialogs(this,"สวัสดี "+RemoteAccess.nickname(this)+" 👋",0);welcome.message("ดีใจที่ได้เจอกันอีกครั้ง");welcome.actions(null,"ตกลง",null);
    welcomeDialog=welcome.show();welcomeDialog.setOnDismissListener(d->{RemoteAccess.prefs(this).edit().putBoolean("restored_name_notice",false).apply();welcomeDialog=null;});
   }return;
  }
  boolean needsName=RemoteAccess.needsName(this);
  if(onboardingDialog!=null&&namingDialog!=needsName)closeOnboarding();
  if(onboardingDialog==null){
   namingDialog=needsName;
   Dialogs dialog=new Dialogs(this,needsName?"สวัสดีเพื่อนใหม่ 👋":"กำลังหาชื่อของคุณ",0);
   if(needsName){
    dialog.message("ให้เราเรียกคุณว่าอะไรดี");
    EditText input=new EditText(this);input.setSingleLine();input.setHint("ชื่อเล่นของคุณ");input.setTextColor(Ui.TEXT);input.setHintTextColor(Ui.MUTED);input.setTextSize(16);input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(80)});input.setBackground(Ui.background(this,Ui.SECONDARY,false));int pad=Ui.dp(this,14);input.setPadding(pad,pad,pad,pad);input.setText(draftName);dialog.add(input,16);
    nameSubmit=Ui.button(this,draftName.isBlank()?"เริ่มกันเลย":"เรียกฉันว่า "+draftName,true);nameSubmit.setMaxLines(2);nameSubmit.setEllipsize(android.text.TextUtils.TruncateAt.END);dialog.add(nameSubmit,16);
    input.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void afterTextChanged(android.text.Editable e){}public void onTextChanged(CharSequence value,int a,int b,int c){draftName=value.toString();nameSubmit.setText(draftName.isBlank()?"เริ่มกันเลย":"เรียกฉันว่า "+draftName.trim());}});
    nameSubmit.setOnClickListener(v->{
     String name=input.getText().toString().trim();
     if(name.isEmpty()||name.codePointCount(0,name.length())>40||name.codePoints().anyMatch(Character::isISOControl)){input.setError("บอกชื่อเล่นให้เรารู้จักหน่อยนะ (1–40 ตัวอักษร)");return;}
     if(RemoteAccess.checking())return;
     try{RemoteAccess.submit(this,name,success->{if(!isDestroyed())renderAccess();});closeOnboarding();renderAccess();}catch(IllegalStateException alreadyKnown){renderAccess();}
    });
   }else{
    lookupMessage=Ui.text(this,"",14);lookupMessage.setTextColor(Ui.MUTED);lookupMessage.setGravity(Gravity.CENTER);dialog.add(lookupMessage,12);
    lookupRetry=Ui.button(this,"ลองเชื่อมต่ออีกครั้ง",true);lookupRetry.setOnClickListener(v->RemoteAccess.check(this,success->{if(!isDestroyed())renderAccess();}));dialog.add(lookupRetry,16);
    Button network=Ui.button(this,"เปิดการตั้งค่าแอป");network.setOnClickListener(v->{try{startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName())));}catch(ActivityNotFoundException e){Toast.makeText(this,"เปิดหน้าข้อมูลแอปจากการตั้งค่าเครื่องได้เลยนะ",Toast.LENGTH_LONG).show();}});dialog.add(network,8);
   }
   onboardingDialog=dialog.show();onboardingDialog.setCancelable(false);onboardingDialog.setCanceledOnTouchOutside(false);
   onboardingDialog.setOnKeyListener((d,key,event)->{if(key==KeyEvent.KEYCODE_BACK){if(event.getAction()==KeyEvent.ACTION_UP)finish();return true;}return false;});
  }
  if(nameSubmit!=null)nameSubmit.setEnabled(!RemoteAccess.checking());
  if(lookupMessage!=null)lookupMessage.setText(RemoteAccess.checking()?"กำลังเชื่อมต่อระบบ…\nรอสักครู่นะ":RemoteAccess.status(this));
  if(lookupRetry!=null)lookupRetry.setEnabled(RemoteAccess.configured()&&!RemoteAccess.checking());
 }
 private void closeOnboarding(){if(onboardingDialog!=null){onboardingDialog.dismiss();onboardingDialog=null;}nameSubmit=null;lookupMessage=null;lookupRetry=null;}
 @Override protected void onSaveInstanceState(Bundle state){state.putString("draft_name",draftName);super.onSaveInstanceState(state);}
 private void connectionHelp(){
  Dialogs help=new Dialogs(this,"ช่วยเหลือการเชื่อมต่อ",android.R.drawable.ic_menu_info_details);help.message("หากยังเชื่อมต่อไม่ได้ ลองตรวจอินเทอร์เน็ตแล้วกดเชื่อมต่ออีกครั้ง\nผู้ดูแลอาจขอรหัสเครื่องเพื่อช่วยตรวจสอบให้คุณ");
  Button code=Ui.button(this,"คัดลอกรหัสเครื่อง");code.setOnClickListener(v->{try{String id=RemoteAccess.deviceCode(this);((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("P2C_X device",id));Toast.makeText(this,"คัดลอกรหัสแล้ว",Toast.LENGTH_SHORT).show();}catch(Exception e){Toast.makeText(this,"ยังอ่านรหัสเครื่องไม่ได้ ลองอีกครั้งนะ",Toast.LENGTH_SHORT).show();}});help.add(code,16);help.actions("ปิด",null,null);help.show();
 }
}

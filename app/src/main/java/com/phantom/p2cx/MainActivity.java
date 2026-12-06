package com.phantom.p2cx;
import android.app.*;
import android.content.*;
import android.os.Bundle;
import android.view.*;
import android.graphics.Typeface;
import android.widget.*;

public final class MainActivity extends Activity {
 private TextView connectionStatus, accessStatus, requiredVersion;
 private EditText nicknameInput;
 private Button register, galleryButton, retry;
 private LinearLayout usage, settingsPanel, updateGate;
 private android.net.ConnectivityManager connectivity;
 private android.net.ConnectivityManager.NetworkCallback networkCallback;
 private Dialog networkDialog;
 private boolean networkNoticeShown, returningFromNetworkSettings;
 private final Runnable accessChanged=this::renderAccess;
 private final Runnable updateConnection=()->{if(connectionStatus!=null)connectionStatus.setText(ModuleSettings.shared(this)?"✓ LSPosed พร้อมใช้งาน":"เปิดโมดูลใน LSPosed แล้วเปิดแอปอีกครั้ง");};
 @Override protected void onStart(){super.onStart();ModuleSettings.observe(updateConnection);ModuleSettings.sync(this);RemoteAccess.observe(accessChanged);RemoteAccess.check(this,null);watchNetworkAccess();}
 @Override protected void onResume(){super.onResume();if(returningFromNetworkSettings){returningFromNetworkSettings=false;if(RemoteAccess.named(this))RemoteAccess.check(this,success->renderAccess());}}
 @Override protected void onStop(){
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
  networkDialog=Dialogs.notice(this,"อนุญาตการเชื่อมต่อ","เปิดการใช้อินเทอร์เน็ตให้ P2C_X เพื่อลงทะเบียนและตรวจสิทธิ์\n\nการตั้งค่าแอป → การใช้อินเทอร์เน็ต → Allow network access",android.R.drawable.ic_menu_manage,"ภายหลัง","เปิดการตั้งค่า",()->{
   Intent intent=new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName()));
   try{startActivity(intent);returningFromNetworkSettings=true;}catch(ActivityNotFoundException e){Toast.makeText(this,"กรุณาเปิดข้อมูลแอป P2C_X ในการตั้งค่าเครื่อง",Toast.LENGTH_LONG).show();}
  });
 }
 @Override public void onCreate(Bundle saved){
  super.onCreate(saved);ModuleSettings.initialize(this);
  LinearLayout root=Ui.root(this),content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setPadding(0,Ui.dp(this,12),0,Ui.dp(this,20));
  ScrollView scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
  LinearLayout header=Ui.row(this);header.setPadding(0,Ui.dp(this,8),0,Ui.dp(this,22));content.addView(header);
  ImageView icon=new ImageView(this);icon.setImageResource(R.mipmap.ic_launcher);header.addView(icon,new LinearLayout.LayoutParams(Ui.dp(this,48),Ui.dp(this,48)));Ui.space(header,12);
  LinearLayout heading=new LinearLayout(this);heading.setOrientation(LinearLayout.VERTICAL);header.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
  TextView title=Ui.text(this,"P2C_X",25);title.setTypeface(Typeface.create("sans-serif-medium",0));heading.addView(title);
  TextView subtitle=Ui.text(this,"เลือกภาพได้ในจังหวะของคุณ",13);subtitle.setTextColor(Ui.MUTED);heading.addView(subtitle);
  LinearLayout account=section(content,"บัญชีและสิทธิ์");
  accessStatus=Ui.text(this,"",14);accessStatus.setTypeface(Typeface.create("sans-serif-medium",0));item(account,accessStatus);
  nicknameInput=new EditText(this);nicknameInput.setHint("ชื่อเล่นของคุณ");nicknameInput.setSingleLine();nicknameInput.setTextColor(Ui.TEXT);nicknameInput.setHintTextColor(Ui.MUTED);nicknameInput.setTextSize(14);nicknameInput.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(80)});nicknameInput.setBackground(Ui.background(this,Ui.SECONDARY,false));nicknameInput.setPadding(Ui.dp(this,14),Ui.dp(this,10),Ui.dp(this,14),Ui.dp(this,10));item(account,nicknameInput);
  register=Ui.button(this,"ยืนยันชื่อและลงทะเบียน",true);item(account,register);
  register.setOnClickListener(v->{
   String name=nicknameInput.getText().toString().trim();
   if(name.isEmpty()||name.codePointCount(0,name.length())>40||name.codePoints().anyMatch(Character::isISOControl)){nicknameInput.setError("กรอกชื่อเล่น 1–40 ตัวอักษร");return;}
   Dialogs dialog=new Dialogs(this,"ยืนยันชื่อเล่น",android.R.drawable.ic_menu_myplaces);dialog.highlight(name);dialog.message("ใช้ชื่อนี้เพื่อลงทะเบียน เปลี่ยนชื่อภายหลังได้ผ่านแอดมิน\nสิทธิ์ใช้งานเป็นไปตามการอนุมัติของระบบ");
   dialog.actions("แก้ไขชื่อ","ยืนยัน",()->{RemoteAccess.submit(this,name,success->{if(!isDestroyed())renderAccess();});renderAccess();});dialog.show();
  });
  LinearLayout actions=Ui.row(this);retry=Ui.button(this,"ตรวจสิทธิ์");retry.setOnClickListener(v->RemoteAccess.check(this,success->{if(!isDestroyed())renderAccess();}));actions.addView(retry,new LinearLayout.LayoutParams(0,-2,1));Ui.space(actions,8);
  Button code=Ui.button(this,"คัดลอกรหัสเครื่อง");code.setOnClickListener(v->{try{String id=RemoteAccess.deviceCode(this);((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("P2C_X device",id));Toast.makeText(this,"คัดลอกรหัสแล้ว",Toast.LENGTH_SHORT).show();}catch(Exception e){Toast.makeText(this,"อ่านรหัสเครื่องไม่ได้",Toast.LENGTH_SHORT).show();}});actions.addView(code,new LinearLayout.LayoutParams(0,-2,1));item(account,actions);
  updateGate=section(content,"กรุณาอัปเดตเพื่อใช้งาน");
  TextView explanation=Ui.text(this,"เวอร์ชันนี้ต่ำกว่าเกณฑ์ที่แอดมินกำหนด\nระงับการทำงานของโมดูลจนกว่าจะอัปเดต",14);explanation.setTextColor(Ui.MUTED);item(updateGate,explanation);
  requiredVersion=Ui.text(this,"",15);item(updateGate,requiredVersion);
  Button update=Ui.button(this,"ดาวน์โหลดอัปเดต",true);update.setOnClickListener(v->openUpdates());item(updateGate,update);
  usage=section(content,"การใช้งาน");
  connectionStatus=Ui.text(this,"",13);connectionStatus.setTextColor(Ui.ACCENT);item(usage,connectionStatus);
  Switch enabled=toggle("เลือกภาพแทนกล้อง",ModuleSettings.enabled(this));enabled.setOnCheckedChangeListener((v,on)->ModuleSettings.setEnabled(this,on));item(usage,enabled);
  galleryButton=Ui.button(this,"เปิดแกลเลอรี่",true);galleryButton.setOnClickListener(v->{Intent i=new Intent(this,GalleryActivity.class);i.putExtra("standalone",true);startActivity(i);});item(usage,galleryButton);
  settingsPanel=section(content,"การตั้งค่า");Switch boot=toggle("เปิดใช้เมื่อเปิดเครื่อง",ModuleSettings.startOnBoot(this));boot.setOnCheckedChangeListener((v,on)->ModuleSettings.setStartOnBoot(this,on));item(settingsPanel,boot);
  Button help=Ui.button(this,"คู่มือการใช้งาน  ›");help.setOnClickListener(v->Dialogs.notice(this,"เริ่มใช้งาน P2C_X","เลือกแอปเป้าหมายใน scope ของ LSPosed แล้วเปิดแอปเป้าหมายใหม่\n\nเพิ่ม Tile P2C_X เพื่อเปิด–ปิดจากแถบตั้งค่าด่วน\n\nส่งเฉพาะชื่อเล่น รหัสเครื่อง รุ่น เวอร์ชัน และยอดใช้งานรายวัน ไม่มีการอัปโหลดภาพ",android.R.drawable.ic_menu_info_details,"ปิด",null,null));item(settingsPanel,help);
  LinearLayout about=section(content,"เวอร์ชัน "+BuildConfig.VERSION_NAME+"  ·  Stable");Button updates=Ui.button(this,"ตรวจสอบอัปเดต  ›");updates.setOnClickListener(v->openUpdates());item(about,updates);
  updateConnection.run();renderAccess();
 }
 private void openUpdates(){startActivity(new Intent(this,UpdateActivity.class));}
 private Switch toggle(String title,boolean checked){Switch view=new Switch(this);view.setText(title);view.setTextSize(14);view.setTextColor(Ui.TEXT);view.setMinHeight(Ui.dp(this,48));view.setThumbTintList(new android.content.res.ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{Ui.ACCENT,Ui.MUTED}));view.setChecked(checked);return view;}
 private LinearLayout section(LinearLayout parent,String label){LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);int pad=Ui.dp(this,18);panel.setPadding(pad,pad,pad,pad);panel.setBackground(Ui.background(this,Ui.SURFACE,false));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=Ui.dp(this,14);parent.addView(panel,p);TextView title=Ui.text(this,label,16);title.setTypeface(Typeface.create("sans-serif-medium",0));panel.addView(title);return panel;}
 private void item(LinearLayout parent,View child){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=Ui.dp(this,12);parent.addView(child,p);}
 private void renderAccess(){
  if(accessStatus==null)return;
  boolean named=RemoteAccess.named(this),required=RemoteAccess.updateRequired(this);
  accessStatus.setText((named?RemoteAccess.nickname(this)+" · ":"")+RemoteAccess.status(this));
  nicknameInput.setVisibility(named?View.GONE:View.VISIBLE);register.setVisibility(named?View.GONE:View.VISIBLE);register.setEnabled(RemoteAccess.configured()&&!RemoteAccess.checking());
  retry.setEnabled(named&&!RemoteAccess.checking());retry.setText(RemoteAccess.checking()?"กำลังตรวจสิทธิ์…":"ตรวจสิทธิ์");
  galleryButton.setEnabled(RemoteAccess.allowed(this));updateGate.setVisibility(required?View.VISIBLE:View.GONE);usage.setVisibility(required?View.GONE:View.VISIBLE);settingsPanel.setVisibility(required?View.GONE:View.VISIBLE);
  requiredVersion.setText("เวอร์ชันปัจจุบัน  "+BuildConfig.VERSION_NAME+"\nขั้นต่ำที่อนุญาต  "+RemoteAccess.minimumVersion(this));
 }
}

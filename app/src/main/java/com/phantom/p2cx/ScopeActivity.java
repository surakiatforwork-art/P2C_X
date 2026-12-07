package com.phantom.p2cx;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.widget.*;
import io.github.libxposed.service.XposedService;
import java.util.*;

/** Module-owned scope requests; framework confirmation remains authoritative. */
public final class ScopeActivity extends Activity {
    private LinearLayout list;
    private TextView status, summary;
    private boolean scopedOnly;
    private Button allFilter, scopeFilter;
    private EditText search;
    private List<Row> appRows=Collections.emptyList();
    private String listMessage;
    private boolean loading, requesting;
    private final Runnable changed=this::refresh;
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout root=Ui.root(this);
        LinearLayout toolbar=Ui.row(this);toolbar.setPadding(0,Ui.dp(this,10),0,Ui.dp(this,8));
        Button back=Ui.icon(this,"‹","กลับหน้าหลัก",false);back.setOnClickListener(v->finish());toolbar.addView(back,new LinearLayout.LayoutParams(Ui.dp(this,44),Ui.dp(this,48)));
        TextView heading=Ui.text(this,"จัดการแอป",23);heading.setTypeface(android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL));toolbar.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        Button reload=Ui.icon(this,"↻","โหลดรายชื่อแอปใหม่",false);reload.setOnClickListener(v->refresh());toolbar.addView(reload,new LinearLayout.LayoutParams(Ui.dp(this,48),Ui.dp(this,48)));root.addView(toolbar);
        TextView intro=Ui.text(this,"เลือกแอปและกำหนดวิธีส่งภาพจากแกลเลอรี่",13);intro.setTextColor(Ui.MUTED);add(root,intro);
        LinearLayout searchRow=Ui.row(this);
        search=new EditText(this);search.setSingleLine();search.setHint("ค้นหาชื่อแอปหรือแพ็กเกจ");search.setTextSize(14);search.setTextColor(Ui.TEXT);search.setHintTextColor(Ui.MUTED);search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        search.setBackground(Ui.background(this,Ui.SURFACE,false));int pad=Ui.dp(this,14);search.setPadding(pad,pad,pad,pad);searchRow.addView(search,new LinearLayout.LayoutParams(0,Ui.dp(this,52),1));Ui.space(searchRow,6);
        Button clear=Ui.button(this,"×");clear.setTextSize(22);clear.setContentDescription("ล้างคำค้นหา");clear.setOnClickListener(v->search.setText(""));searchRow.addView(clear,new LinearLayout.LayoutParams(Ui.dp(this,48),Ui.dp(this,52)));add(root,searchRow);
        LinearLayout filters=Ui.row(this);
        allFilter=Ui.button(this,"ทั้งหมด");allFilter.setOnClickListener(v->{scopedOnly=false;renderRows();});filters.addView(allFilter,new LinearLayout.LayoutParams(0,-2,1));Ui.space(filters,8);
        scopeFilter=Ui.button(this,"ใน scope");scopeFilter.setOnClickListener(v->{scopedOnly=true;renderRows();});filters.addView(scopeFilter,new LinearLayout.LayoutParams(0,-2,1));add(root,filters);
        summary=Ui.text(this,"กำลังโหลดรายชื่อแอป…",12);summary.setTextColor(Ui.MUTED);add(root,summary);
        ScrollView scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);scroll.setClipToPadding(false);scroll.setPadding(0,Ui.dp(this,4),0,Ui.dp(this,16));
        list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);scroll.addView(list);LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,0,1);sp.topMargin=Ui.dp(this,8);root.addView(scroll,sp);
        Button restart=Ui.button(this,"การบังคับหยุดและสิทธิ์ root");restart.setOnClickListener(v->restartSettings());LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.topMargin=Ui.dp(this,8);rp.bottomMargin=Ui.dp(this,8);root.addView(restart,rp);
        search.addTextChangedListener(new android.text.TextWatcher(){
            @Override public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            @Override public void onTextChanged(CharSequence s,int start,int before,int count){renderRows();}
            @Override public void afterTextChanged(android.text.Editable s){}
        });
        if(saved!=null){scopedOnly=saved.getBoolean("scoped_only",false);search.setText(saved.getString("app_query",""));}
        renderRows();
    }
    private void restartSettings(){
        Dialogs dialog=new Dialogs(this,"การเริ่มแอปใหม่",android.R.drawable.ic_menu_manage);
        dialog.message("หลังเพิ่ม scope ให้บังคับหยุดแล้วเปิดแอปใหม่เพื่อโหลดโมดูล หากไม่มี root จะพาไปหน้าตั้งค่าแอป ไม่ล้างข้อมูลแอป");
        status=Ui.text(this,"สิทธิ์ root จะตรวจใหม่ทุกครั้งที่ใช้งาน",13);status.setTextColor(Ui.MUTED);dialog.add(status,12);
        Button request=Ui.button(this,"ขอ / ตรวจสิทธิ์ root");request.setOnClickListener(v->AppRestart.requestRoot(this,status));dialog.add(request,12);
        Switch offer=new Switch(this);offer.setText("เสนอให้บังคับหยุดหลังเพิ่ม scope สำเร็จ");offer.setTextColor(Ui.TEXT);offer.setTextSize(14);offer.setMinHeight(Ui.dp(this,48));offer.setChecked(getPreferences(0).getBoolean("offer_restart",true));offer.setOnCheckedChangeListener((v,on)->getPreferences(0).edit().putBoolean("offer_restart",on).apply());dialog.add(offer,12);
        dialog.actions("ปิด",null,null);dialog.show();
    }
    private void add(LinearLayout parent,android.view.View child) { LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=Ui.dp(this,12);parent.addView(child,p); }
    @Override protected void onStart(){super.onStart();ModuleSettings.observe(changed);}
    @Override protected void onStop(){ModuleSettings.unobserve(changed);super.onStop();}
    @Override protected void onSaveInstanceState(Bundle state){state.putBoolean("scoped_only",scopedOnly);state.putString("app_query",search.getText().toString());super.onSaveInstanceState(state);}
    private void refresh() {
        if(loading||isDestroyed()||isFinishing()||list==null)return;
        loading=true;
        new Thread(()->{
            List<Row> rows=new ArrayList<>(); Set<String> scoped=new HashSet<>();String error=null;
            XposedService service=ModuleSettings.scopeService();
            if(service!=null)try{scoped.addAll(service.getScope());}catch(RuntimeException e){error="อ่าน scope ไม่สำเร็จ กรุณาเปิด LSPosed แล้วลองใหม่";}
            else error="ยังไม่เชื่อมต่อ LSPosed • เปิดใช้งานโมดูลใน LSPosed ก่อน";
            PackageManager pm=getPackageManager();Set<String> names=new HashSet<>(scoped);
            for(var info:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0))names.add(info.activityInfo.packageName);
            for(String name:names)try{
                ApplicationInfo app=pm.getApplicationInfo(name,0);
                if(ModuleIdentity.modulePackage(name)||(app.flags&ApplicationInfo.FLAG_SYSTEM)!=0)continue;
                rows.add(new Row(name,pm.getApplicationLabel(app).toString(),scoped.contains(name),loadIcon(pm,app)));
            }catch(PackageManager.NameNotFoundException ignored){}
            rows.sort(Comparator.comparing((Row r)->!r.scoped).thenComparing(r->r.label,String.CASE_INSENSITIVE_ORDER));
            String message=error;
            runOnUiThread(()->{loading=false;if(isDestroyed()||isFinishing())return;appRows=rows;listMessage=message;renderRows();});
        },"P2CX-scope-list").start();
    }
    private android.graphics.drawable.Drawable loadIcon(PackageManager pm,ApplicationInfo app){
        try{
            android.graphics.drawable.Drawable original=pm.getApplicationIcon(app);
            int size=Ui.dp(this,48);android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(size,size,android.graphics.Bitmap.Config.ARGB_8888);
            original.setBounds(0,0,size,size);original.draw(new android.graphics.Canvas(bitmap));
            return new android.graphics.drawable.BitmapDrawable(getResources(),bitmap);
        }catch(RuntimeException unavailable){return pm.getDefaultActivityIcon();}
    }
    private void renderRows(){
        if(list==null)return;list.removeAllViews();Ui.select(allFilter,!scopedOnly);Ui.select(scopeFilter,scopedOnly);
        if(listMessage!=null){TextView notice=Ui.text(this,listMessage,13);notice.setTextColor(Ui.MUTED);notice.setPadding(Ui.dp(this,12),Ui.dp(this,12),Ui.dp(this,12),Ui.dp(this,12));notice.setBackground(Ui.background(this,Ui.SECONDARY,false));add(list,notice);}
        String query=search.getText().toString().trim().toLowerCase(Locale.ROOT);int matches=0;int scoped=0;
        for(Row row:appRows){
            if(row.scoped)scoped++;
            if(scopedOnly&&!row.scoped)continue;
            if(!query.isEmpty()&&!row.label.toLowerCase(Locale.ROOT).contains(query)&&!row.name.toLowerCase(Locale.ROOT).contains(query))continue;
            matches++;
            LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);int pad=Ui.dp(this,16);card.setPadding(pad,pad,pad,pad);card.setBackground(Ui.background(this,Ui.SURFACE,false));
            LinearLayout header=Ui.row(this);ImageView icon=new ImageView(this);icon.setImageDrawable(row.icon);icon.setScaleType(ImageView.ScaleType.FIT_CENTER);icon.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);header.addView(icon,new LinearLayout.LayoutParams(Ui.dp(this,48),Ui.dp(this,48)));Ui.space(header,12);
            LinearLayout identity=new LinearLayout(this);identity.setOrientation(LinearLayout.VERTICAL);TextView name=Ui.text(this,row.label,16);name.setTypeface(android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL));name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);identity.addView(name);
            TextView pkg=Ui.text(this,row.name,11);pkg.setTextColor(Ui.MUTED);pkg.setSingleLine();pkg.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);identity.addView(pkg);header.addView(identity,new LinearLayout.LayoutParams(0,-2,1));card.addView(header);
            TextView state=Ui.text(this,row.scoped?"●  อยู่ใน scope แล้ว":"○  ยังไม่ได้เพิ่ม scope",12);state.setTextColor(row.scoped?Ui.ACCENT:Ui.MUTED);add(card,state);
            TextView method=Ui.text(this,"วิธี: "+RouteProfiles.label(RouteProfiles.read(this,row.name)),13);method.setTextColor(Ui.MUTED);add(card,method);
            LinearLayout actions=Ui.row(this);Button configure=Ui.button(this,"วิธีส่งภาพ");configure.setContentDescription("เลือกวิธีส่งภาพของ "+row.label);configure.setOnClickListener(v->chooseMethod(row));actions.addView(configure,new LinearLayout.LayoutParams(0,-2,1));Ui.space(actions,8);
            Button action=Ui.button(this,row.scoped?"บังคับหยุด":"เพิ่ม scope",!row.scoped);action.setContentDescription((row.scoped?"บังคับหยุด ":"เพิ่ม scope ")+row.label);action.setOnClickListener(v->{if(row.scoped)AppRestart.confirm(this,row.name,row.label);else request(row);});actions.addView(action,new LinearLayout.LayoutParams(0,-2,1));add(card,actions);add(list,card);
        }
        summary.setText("แสดง "+matches+" แอป  ·  ใน scope "+scoped+" แอป");
        if(matches==0){TextView empty=Ui.text(this,loading?"กำลังโหลดรายชื่อแอป…":query.isEmpty()?(scopedOnly?"ยังไม่มีแอปใน scope":"ไม่พบแอปที่แสดงได้"):"ไม่พบแอปที่ตรงกับคำค้นหา",14);empty.setTextColor(Ui.MUTED);empty.setGravity(android.view.Gravity.CENTER);empty.setPadding(0,Ui.dp(this,32),0,Ui.dp(this,32));add(list,empty);}
    }
    private void chooseMethod(Row row){
        Dialogs dialog=new Dialogs(this,"วิธีส่งภาพของ "+row.label,android.R.drawable.ic_menu_camera);
        dialog.message("เลือกวิธีเองและบันทึกแยกแต่ละแอป ไม่มีการสลับวิธีอัตโนมัติ\nค่าเริ่มต้นอ้างอิงรูปแบบของแอปที่เคยทดสอบ อาจต้องปรับตามเวอร์ชันหรือโหมดกล้อง");
        RadioGroup group=new RadioGroup(this);group.setOrientation(LinearLayout.VERTICAL);
        List<Integer> choiceIds=new ArrayList<>();
        String current=RouteProfiles.read(this,row.name);
        for(int i=0;i<RouteProfiles.IDS.size();i++){
            RadioButton choice=new RadioButton(this);choice.setId(android.view.View.generateViewId());choiceIds.add(choice.getId());choice.setText(RouteProfiles.LABELS.get(i));choice.setTextColor(Ui.TEXT);choice.setTextSize(14);choice.setMinHeight(Ui.dp(this,48));
            if(RouteProfiles.IDS.get(i).equals("timestamp-native")&&!row.name.equals(TimestampHook.PACKAGE))choice.setEnabled(false);
            group.addView(choice);if(RouteProfiles.IDS.get(i).equals(current))group.check(choice.getId());
        }
        dialog.add(group,12);
        TextView methodHelp=Ui.text(this,RouteProfiles.help(current),13);methodHelp.setTextColor(Ui.MUTED);dialog.add(methodHelp,12);
        group.setOnCheckedChangeListener((v,id)->{int i=choiceIds.indexOf(id);if(i>=0)methodHelp.setText(RouteProfiles.help(RouteProfiles.IDS.get(i)));});
        TextView recommendation=Ui.text(this,"ค่าแนะนำของแอป: "+RouteProfiles.label(RouteProfiles.defaultRoute(row.name))+"\nหากไม่ใช่โหมดกล้องที่ตรงกัน วิธีนี้จะไม่ทำงาน",13);recommendation.setTextColor(Ui.ACCENT);dialog.add(recommendation,12);
        TextView pending=Ui.text(this,"WebView / Canvas และวิธีเตรียมไว้อื่น ๆ: ยังไม่เชื่อมต่อการทำงานจริง จึงยังเลือกใช้งานไม่ได้",13);pending.setTextColor(Ui.MUTED);dialog.add(pending,12);
        Button reset=Ui.button(this,"ใช้ค่าเริ่มต้นของแอป");reset.setOnClickListener(v->group.check(choiceIds.get(RouteProfiles.IDS.indexOf(RouteProfiles.defaultRoute(row.name)))));dialog.add(reset,12);
        dialog.actions("ยกเลิก","บันทึก",()->{
            int choice=choiceIds.indexOf(group.getCheckedRadioButtonId());if(choice<0||choice>=RouteProfiles.IDS.size())return;
            if(RouteProfiles.save(this,row.name,RouteProfiles.IDS.get(choice))){
                renderRows();Toast.makeText(this,ModuleSettings.shared(this)?"บันทึกวิธีแล้ว • ใช้กับการถ่ายครั้งถัดไป":"บันทึกวิธีแล้ว • รอเชื่อมต่อ LSPosed เพื่อส่งค่า",Toast.LENGTH_LONG).show();
            }else Toast.makeText(this,"บันทึกไม่สำเร็จ กรุณาลองใหม่",Toast.LENGTH_LONG).show();
        });dialog.show();
    }
    private void request(Row row) {
        if(requesting)return;
        XposedService service=ModuleSettings.scopeService();
        if(service==null){Toast.makeText(this,"ยังไม่เชื่อมต่อ LSPosed",Toast.LENGTH_LONG).show();return;}
        requesting=true;
        try{service.requestScope(Collections.singletonList(row.name),new XposedService.OnScopeEventListener(){
            @Override public void onScopeRequestApproved(List<String> approved){
                // Re-query the framework on a worker before offering any privileged action.
                new Thread(()->{
                    boolean verified=false;
                    try{verified=approved!=null&&approved.contains(row.name)&&service.getScope().contains(row.name);}catch(RuntimeException ignored){}
                    boolean ready=verified;
                    runOnUiThread(()->{requesting=false;if(isDestroyed()||isFinishing())return;refresh();
                        if(ready){
                            if(getPreferences(0).getBoolean("offer_restart",true))AppRestart.confirm(ScopeActivity.this,row.name,row.label);
                            else Toast.makeText(ScopeActivity.this,"เพิ่ม scope แล้ว กรุณาบังคับหยุดและเปิดแอปใหม่",Toast.LENGTH_LONG).show();
                        }else Toast.makeText(ScopeActivity.this,"ยังยืนยัน scope ไม่ได้ กรุณาตรวจใน LSPosed",Toast.LENGTH_LONG).show();
                    });
                },"P2CX-scope-confirm").start();
            }
            @Override public void onScopeRequestFailed(String reason){runOnUiThread(()->{requesting=false;if(!isDestroyed()&&!isFinishing())Dialogs.notice(ScopeActivity.this,"ยังไม่ได้เพิ่ม scope","คำขอไม่ได้รับอนุมัติหรือเฟรมเวิร์กไม่รองรับ กรุณาตรวจใน LSPosed\nไม่มีการบังคับหยุดแอป",android.R.drawable.ic_menu_info_details,"ปิด",null,null);});}
        });}catch(RuntimeException e){requesting=false;Toast.makeText(this,"ส่งคำขอไม่ได้ กรุณาเพิ่ม scope ผ่าน LSPosed",Toast.LENGTH_LONG).show();}
    }
    private static final class Row { final String name,label;final boolean scoped;final android.graphics.drawable.Drawable icon;Row(String name,String label,boolean scoped,android.graphics.drawable.Drawable icon){this.name=name;this.label=label;this.scoped=scoped;this.icon=icon;} }
}

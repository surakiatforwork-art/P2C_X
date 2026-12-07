package com.phantom.p2cx;

import android.app.*;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.view.*;
import android.widget.*;

/** Shared app-owned dialogs. Android permission and installer dialogs remain system-owned. */
final class Dialogs {
    final Dialog dialog;
    final LinearLayout content;
    private final Activity activity;
    Dialogs(Activity activity, String title, int icon) {
        this.activity = activity;
        Ui.configure(activity);
        dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        content = new LinearLayout(activity); content.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(activity, 22); content.setPadding(pad,pad,pad,pad);
        android.graphics.drawable.GradientDrawable surface = Ui.background(activity, Ui.SURFACE, false);
        surface.setCornerRadius(Ui.dp(activity,24)); content.setBackground(surface);
        if(icon!=0){ImageView symbol = new ImageView(activity); symbol.setImageResource(icon);
        symbol.setColorFilter(Ui.ACCENT); symbol.setPadding(Ui.dp(activity,10),Ui.dp(activity,10),Ui.dp(activity,10),Ui.dp(activity,10));
        symbol.setBackground(Ui.background(activity,Ui.SECONDARY,false));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(Ui.dp(activity,48),Ui.dp(activity,48)); ip.gravity=Gravity.CENTER; content.addView(symbol,ip);}
        TextView heading=Ui.text(activity,title,20); heading.setGravity(Gravity.CENTER); heading.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL)); add(heading,14);
    }
    void add(View view,int gap) { LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.topMargin=Ui.dp(activity,gap); content.addView(view,p); }
    void message(String message) { TextView body=Ui.text(activity,message,14); body.setTextColor(Ui.MUTED); body.setGravity(Gravity.CENTER); body.setLineSpacing(Ui.dp(activity,3),1); add(body,12); }
    void highlight(String value) { TextView text=Ui.text(activity,value,22); text.setGravity(Gravity.CENTER); text.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL)); text.setPadding(12,Ui.dp(activity,10),12,Ui.dp(activity,10)); text.setBackground(Ui.background(activity,Ui.SECONDARY,false)); add(text,14); }
    void actions(String cancel,String confirm,Runnable action) {
        LinearLayout row=Ui.row(activity);
        if(cancel!=null){Button back=Ui.button(activity,cancel); back.setOnClickListener(v->dialog.dismiss()); row.addView(back,new LinearLayout.LayoutParams(0,-2,1));}
        if(confirm!=null){if(cancel!=null)Ui.space(row,10); Button next=Ui.button(activity,confirm,true); next.setOnClickListener(v->{dialog.dismiss(); if(action!=null)action.run();}); row.addView(next,new LinearLayout.LayoutParams(0,-2,1));}
        add(row,20);
    }
    Dialog show() {
        int width=Math.min(activity.getResources().getDisplayMetrics().widthPixels-Ui.dp(activity,36),Ui.dp(activity,400));
        content.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
        int height=Math.min(content.getMeasuredHeight(),activity.getResources().getDisplayMetrics().heightPixels-Ui.dp(activity,88));
        ScrollView scroll=new ScrollView(activity); scroll.setFillViewport(true); scroll.setVerticalScrollBarEnabled(false); scroll.addView(content);
        dialog.setContentView(scroll); dialog.show();
        Window window=dialog.getWindow(); window.setBackgroundDrawable(new ColorDrawable(android.graphics.Color.TRANSPARENT));
        window.setLayout(width,height); window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        WindowManager.LayoutParams params=window.getAttributes(); params.dimAmount=.48f; window.setAttributes(params);
        return dialog;
    }
    static Dialog notice(Activity activity,String title,String message,int icon,String cancel,String confirm,Runnable action) {
        Dialogs view=new Dialogs(activity,title,icon); view.message(message); view.actions(cancel,confirm,action); return view.show();
    }
}

package home.air.a1;

import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.widget.RemoteViews;

public final class A1Widget extends AppWidgetProvider {
    @Override public void onUpdate(Context c,AppWidgetManager manager,int[] ids){refresh(c);}
    static void refresh(Context c){
        AppWidgetManager manager=AppWidgetManager.getInstance(c);if(manager==null)return;
        int[] ids=manager.getAppWidgetIds(new ComponentName(c,A1Widget.class));if(ids.length==0)return;
        SharedPreferences prefs=c.getSharedPreferences("a1",0);String id=prefs.getString("id","");
        RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget);
        v.setTextViewText(R.id.widget_open,"悟净  ·  "+prefs.getString("name."+id,"打开遥控器"));
        int flags=PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE;
        Intent open=new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        v.setOnClickPendingIntent(R.id.widget_open,PendingIntent.getActivity(c,0,open,flags));
        int[] buttons={R.id.widget_power,R.id.widget_quiet,R.id.widget_auto};String[] actions={QuickControl.POWER,QuickControl.QUIET,QuickControl.AUTO};
        for(int i=0;i<buttons.length;i++){
            Intent intent=new Intent(c,A1Widget.class).setAction(actions[i]).putExtra("id",id);
            v.setOnClickPendingIntent(buttons[i],PendingIntent.getBroadcast(c,i,intent,flags));
        }
        manager.updateAppWidget(ids,v);
    }
    @Override public void onReceive(Context c,Intent intent){
        String op=intent.getAction();
        if(QuickControl.POWER.equals(op)||QuickControl.QUIET.equals(op)||QuickControl.AUTO.equals(op)){
            PendingResult result=goAsync();QuickControl.run(c,op,intent.getStringExtra("id"),on->result.finish());
        }else super.onReceive(c,intent);
    }
}

package home.air.a1;

import android.os.Build;
import android.service.quicksettings.*;

public final class A1Tile extends TileService {
    private int revision;
    private String target;
    private boolean connected,pending;
    @Override public void onStartListening(){
        target=getSharedPreferences("a1",0).getString("id","");update(null);
    }
    @Override public void onStopListening(){revision++;connected=false;pending=false;}
    @Override public void onClick(){
        if(pending)return;
        if(!connected){update(null);return;}
        int ticket=revision;
        if(isLocked())unlockAndRun(()->{if(ticket==revision&&connected)update(QuickControl.POWER);});
        else update(QuickControl.POWER);
    }
    private void update(String action){
        int ticket=++revision;pending=true;connected=false;
        Tile current=getQsTile();
        if(current!=null){
            current.setState(Tile.STATE_UNAVAILABLE);
            if(Build.VERSION.SDK_INT>=29)current.setSubtitle(action==null?"正在连接":"正在同步");
            current.updateTile();
        }
        QuickControl.run(this,action,target,on->{
            if(ticket!=revision)return;
            pending=false;connected=on!=null;
            Tile tile=getQsTile();if(tile==null)return;
            tile.setState(Boolean.TRUE.equals(on)?Tile.STATE_ACTIVE:Tile.STATE_INACTIVE);
            tile.setLabel(on==null&&Build.VERSION.SDK_INT<29?"悟净 · 重试":"悟净 A1");
            if(Build.VERSION.SDK_INT>=29)tile.setSubtitle(on==null?"未连接，点按重试":on?"已开启":"已关闭");
            tile.updateTile();
        });
    }
}

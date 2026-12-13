package home.air.a1;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Draw the live fan speed, independently of the speed saved in manual mode. */
final class SpeedDial extends View {
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arc=new RectF(-83,-83,83,83);
    private final Typeface medium=Typeface.create("sans-serif-medium",Typeface.NORMAL);
    private int speed=-1;
    private String caption="正在连接";

    private final int ink,sub,accent;
    SpeedDial(Context context,int ink,int sub,int accent) {
        super(context);this.ink=ink;this.sub=sub;this.accent=accent;
    }

    void show(int rpmPercent,String label) {
        speed=rpmPercent;
        caption=label;
        setContentDescription(label+(speed<0?"":"，实际风速 "+speed+"%"));
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        float scale=Math.min(getWidth()/216f,getHeight()/186f);
        canvas.save();
        canvas.translate(getWidth()/2f,getHeight()*.55f);
        canvas.scale(scale,scale);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeCap(Paint.Cap.ROUND);
        pen.setStrokeWidth(10);
        pen.setColor((accent&0xffffff)|0x26000000);
        canvas.drawArc(arc,135,270,false,pen);
        if (speed>0) {
            pen.setColor(accent);
            canvas.drawArc(arc,135,speed*2.7f,false,pen);
            double a=Math.toRadians(135+speed*2.7);
            pen.setStyle(Paint.Style.FILL); pen.setColor(Color.WHITE);
            canvas.drawCircle((float)Math.cos(a)*83,(float)Math.sin(a)*83,3,pen);
        }
        pen.setStrokeWidth(1.7f);
        for (int i=0;i<=40;i++) {
            canvas.save(); canvas.rotate(135+i*6.75f);
            pen.setColor(i*2.5f<=speed?accent:(sub&0xffffff)|0x55000000);
            canvas.drawLine(68,0,i%5==0?74:71,0,pen); canvas.restore();
        }
        pen.setTextAlign(Paint.Align.CENTER); pen.setTypeface(medium);
        pen.setColor(ink); pen.setTextSize(46);
        String number=speed<0?"—":Integer.toString(speed);
        float w=pen.measureText(number);
        canvas.drawText(number,speed<0?0:-8,10,pen);
        if (speed>=0) {
            pen.setTextSize(15); canvas.drawText("%",w/2+1,9,pen);
        }
        pen.setTextSize(12); pen.setColor(sub);
        canvas.drawText("实际风速",0,33,pen);
        pen.setTextSize(14); pen.setColor(accent);
        canvas.drawText(caption,0,69,pen);
        canvas.restore();
    }
}

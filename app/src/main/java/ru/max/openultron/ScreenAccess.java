package ru.max.openultron;
import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.ArrayList;
public class ScreenAccess extends AccessibilityService {
 static volatile ScreenAccess active;
 @Override protected void onServiceConnected(){active=this;}
 @Override public void onAccessibilityEvent(AccessibilityEvent event){}
 @Override public void onInterrupt(){}
 @Override public void onDestroy(){if(active==this)active=null;super.onDestroy();}
 private void collect(AccessibilityNodeInfo n, ArrayList<AccessibilityNodeInfo> list, int depth){if(n==null||depth>40||list.size()>=60||n.isPassword())return; if(n.isVisibleToUser()&&(n.isClickable()||n.isEditable()||n.isScrollable()||n.getText()!=null||n.getContentDescription()!=null))list.add(n); for(int i=0;i<n.getChildCount()&&list.size()<60;i++)collect(n.getChild(i),list,depth+1);}
 private ArrayList<AccessibilityNodeInfo> nodes(){ArrayList<AccessibilityNodeInfo> a=new ArrayList<>();collect(getRootInActiveWindow(),a,0);return a;}
 String read(){StringBuilder b=new StringBuilder();int i=0;for(AccessibilityNodeInfo n:nodes()){String s=String.valueOf(n.getText()!=null?n.getText():n.getContentDescription());b.append(++i).append(". ").append(s.substring(0,Math.min(120,s.length()))).append(n.isClickable()?" [click]":"").append(n.isEditable()?" [edit]":"").append('\n');}return b.length()==0?"Нет доступных элементов":b.toString();}
 boolean back(){return performGlobalAction(GLOBAL_ACTION_BACK);}
 boolean scroll(boolean down){for(AccessibilityNodeInfo n:nodes())if(n.isScrollable()&&n.performAction(down?AccessibilityNodeInfo.ACTION_SCROLL_FORWARD:AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD))return true;return false;}
 boolean click(String label){AccessibilityNodeInfo match=null;for(AccessibilityNodeInfo n:nodes()){if(label.equals(String.valueOf(n.getText()))||label.equals(String.valueOf(n.getContentDescription()))){if(match!=null)return false;match=n;}}if(match==null)return false;while(match!=null&&!match.isPassword()){if(match.isClickable())return match.performAction(AccessibilityNodeInfo.ACTION_CLICK);match=match.getParent();}return false;}
}
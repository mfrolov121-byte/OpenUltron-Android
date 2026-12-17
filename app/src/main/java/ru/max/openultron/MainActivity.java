package ru.max.openultron;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import android.provider.Settings;
import android.speech.*;
import android.speech.tts.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
public class MainActivity extends Activity {
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private final LocalBrain brain=new LocalBrain();
 private TextToSpeech tts; private boolean voiceReady,busy; private SpeechRecognizer recognizer; private TextView output;private EditText input;private Button send,load;private File model;private String history="";private int generation;
 private final Trading trading=new Trading();
 private void show(String s){if(!isDestroyed())output.setText(s);}
 private Button button(LinearLayout root,String name,Runnable r){Button b=new Button(this);b.setText(name);root.addView(b);b.setOnClickListener(v->r.run());return b;}
 @Override public void onCreate(Bundle state){super.onCreate(state);model=new File(getFilesDir(),"model.task");LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(24,32,24,20);TextView title=new TextView(this);title.setText("◉ OPENULTRON / LOCAL");title.setTextSize(25);root.addView(title);button(root,"Trading",trading::showPanel);input=new EditText(this);input.setHint("Вопрос или команда");root.addView(input);send=button(root,"Выполнить",()->submit(input.getText().toString()));button(root,"Говорить",this::listen);button(root,"Стоп",()->{generation++;if(tts!=null)tts.stop();if(recognizer!=null)recognizer.cancel();show("Отмена ответа. Текущий расчёт может завершаться.");});load=button(root,"Импорт модели .task",()->{if(busy)return;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,7);});button(root,"Разрешение управления экраном",()->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));button(root,"Очистить историю",()->{generation++;history="";getPreferences(0).edit().remove("history").apply();show("История удалена");});output=new TextView(this);ScrollView scroll=new ScrollView(this);scroll.addView(output);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);history=getPreferences(0).getString("history","");show(model.isFile()?"Модель импортирована":"Импортируйте совместимую модель Gemma .task. Команды телефона доступны без модели.");tts=new TextToSpeech(this,status->{if(status==TextToSpeech.SUCCESS&&tts!=null){tts.setLanguage(new Locale("ru","RU"));for(Voice v:tts.getVoices()==null?Collections.<Voice>emptySet():tts.getVoices())if(!v.isNetworkConnectionRequired()&&v.getLocale().getLanguage().equals("ru")){voiceReady=tts.setVoice(v)==TextToSpeech.SUCCESS;break;}}});}
 private void speak(String s){show(s);if(voiceReady&&tts!=null)tts.speak(s,TextToSpeech.QUEUE_FLUSH,null,"reply");}
 private void setBusy(boolean b){busy=b;send.setEnabled(!b);load.setEnabled(!b);}
 private void submit(String raw){String q=raw.trim();if(q.isEmpty()||busy)return;String lower=q.toLowerCase(Locale.ROOT);if(lower.equals("стоп")||lower.equals("отмена")){generation++;if(tts!=null)tts.stop();return;}if(lower.contains("заряд")||lower.equals("батарея")){BatteryManager bm=(BatteryManager)getSystemService(BATTERY_SERVICE);speak("Заряд: "+bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)+"%");return;}if(lower.startsWith("открой ")){openApp(q.substring(7).trim());return;}if(lower.equals("прочитай экран")||lower.equals("назад")||lower.startsWith("нажми ")||lower.startsWith("прокрути")){ScreenAccess a=ScreenAccess.active;if(a==null){show("Включите службу специальных возможностей");return;}if(lower.equals("прочитай экран")){moveTaskToBack(true);int token=++generation;new Handler(Looper.getMainLooper()).postDelayed(()->{if(token!=generation||isDestroyed())return;String screen=a.read();show(screen);if(voiceReady&&tts!=null)tts.speak(screen,TextToSpeech.QUEUE_FLUSH,null,"screen");},900);return;}if(lower.equals("назад")){show(a.back()?"Команда назад принята":"Не выполнено");return;}if(lower.startsWith("прокрути")){show(a.scroll(!lower.contains("вверх"))?"Прокрутка принята":"Не выполнено");return;}new AlertDialog.Builder(this).setMessage("Нажатие на другой экран пока отключено.").setPositiveButton("OK",null).show();return;}setBusy(true);int token=++generation;String context=history;show("Локальная генерация…");worker.execute(()->{String answer;boolean success;try{answer=brain.ask(getApplicationContext(),model,"Отвечай по-русски. Ты Ultron. Не утверждай, что выполнял действия.\n"+context+"\nВопрос: "+q+"\nОтвет:");success=true;}catch(Exception e){answer="Ошибка модели: "+e.getMessage();success=false;}final String result=answer;final boolean ok=success;runOnUiThread(()->{if(isDestroyed())return;setBusy(false);if(token!=generation)return;if(ok){history=context+"\nВопрос: "+q+"\nОтвет: "+result;if(history.length()>1600)history=history.substring(history.length()-1600);getPreferences(0).edit().putString("history",history).apply();}speak(result);});});}
 private void openApp(String label){PackageManager pm=getPackageManager();Intent main=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);ArrayList<ResolveInfo> matches=new ArrayList<>();for(ResolveInfo info:pm.queryIntentActivities(main,0))if(info.loadLabel(pm).toString().equalsIgnoreCase(label))matches.add(info);if(matches.size()!=1){show("Укажите точное название установленного приложения");return;}ResolveInfo r=matches.get(0);try{startActivity(new Intent(main).setClassName(r.activityInfo.packageName,r.activityInfo.name));show("Запуск приложения запрошен");}catch(Exception e){show("Не удалось открыть приложение");}}
 private void listen(){if(busy)return;if(Build.VERSION.SDK_INT<31||!SpeechRecognizer.isOnDeviceRecognitionAvailable(this)){show("Офлайн-распознавание недоступно на устройстве");return;}if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},8);return;}if(tts!=null)tts.stop();if(recognizer!=null)recognizer.destroy();recognizer=SpeechRecognizer.createOnDeviceSpeechRecognizer(this);recognizer.setRecognitionListener(new RecognitionListener(){public void onReadyForSpeech(Bundle b){show("Слушаю");}public void onBeginningOfSpeech(){}public void onRmsChanged(float v){}public void onBufferReceived(byte[] b){}public void onEndOfSpeech(){}public void onError(int e){show("Распознавание: ошибка "+e);}public void onResults(Bundle b){ArrayList<String> a=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);if(a!=null&&!a.isEmpty()){input.setText(a.get(0));submit(a.get(0));}}public void onPartialResults(Bundle b){}public void onEvent(int t,Bundle b){}});recognizer.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE,"ru-RU").putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true));}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request!=7||result!=RESULT_OK||data==null||data.getData()==null||busy)return;setBusy(true);show("Импорт модели…");worker.execute(()->{String status;File temp=new File(getFilesDir(),"model.tmp");try{brain.close();try(InputStream in=getContentResolver().openInputStream(data.getData());FileOutputStream out=new FileOutputStream(temp)){if(in==null)throw new IOException("Файл недоступен");byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}if(temp.length()<1024||!temp.renameTo(model))throw new IOException("Импорт не завершён");status="Модель импортирована. Проверка при первом запросе.";}catch(Exception e){status="Ошибка импорта: "+e.getMessage();}finally{temp.delete();}final String s=status;runOnUiThread(()->{if(!isDestroyed()){setBusy(false);show(s);}});});}
 @Override protected void onDestroy(){generation++;if(recognizer!=null)recognizer.destroy();if(tts!=null)tts.shutdown();worker.execute(brain::close);worker.shutdown();super.onDestroy();}
 @Override protected void onStop(){trading.cancel();super.onStop();}

 // Учебный проект. Не храни в коде токены и пароли.
 // Бинарные опционы — высокий риск потери денег. ИИ не даёт финансовых рекомендаций.
 private final class Trading {
  final String[] assets={"EUR/USD","GBP/JPY","USD/JPY"};
  final int[] seconds={30,60,120};
  final Handler timer=new Handler(Looper.getMainLooper());
  final ArrayDeque<String> entries=new ArrayDeque<>();
  Dialog panel;
  AlertDialog confirm;
  Switch real,auto;
  Spinner asset,expiry;
  EditText amount;
  RadioGroup directions;
  RadioButton up,down;
  TextView info,log;
  Button trade,stop;
  int balance=1000,used,remaining;
  boolean locked;
  void showPanel(){
   if(panel==null){
    panel=new Dialog(MainActivity.this);
    panel.setTitle("Trading");
    LinearLayout root=new LinearLayout(MainActivity.this);
    root.setOrientation(LinearLayout.VERTICAL);
    int pad=(int)(16*getResources().getDisplayMetrics().density);
    root.setPadding(pad,pad,pad,pad);
    TextView title=new TextView(MainActivity.this);
    title.setText("Trading · Учебный симулятор");title.setTextSize(22);root.addView(title);
    real=new Switch(MainActivity.this);real.setText("Реал (ручная имитация)");root.addView(real);
    auto=new Switch(MainActivity.this);auto.setText("Автодемо: до 3 за серию");root.addView(auto);
    info=new TextView(MainActivity.this);root.addView(info);
    asset=choices(root,"Актив",assets);
    expiry=choices(root,"Экспирация",new String[]{"30 сек","60 сек","120 сек"});
    amount=new EditText(MainActivity.this);amount.setHint("Сумма в учебных единицах");
    amount.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
    amount.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(4)});
    root.addView(amount);
    directions=new RadioGroup(MainActivity.this);
    up=direction("Вверх");down=direction("Вниз");root.addView(directions);
    trade=button(root,"Сделать сделку",this::ask);
    stop=button(root,"Стоп-режим",()->{locked=true;cancel();record("Стоп-режим включён");refresh();});
    log=new TextView(MainActivity.this);root.addView(log);
    TextView warning=new TextView(MainActivity.this);warning.setTextSize(19);
    warning.setText("Учебный проект. Не храни в коде токены и пароли. Бинарные опционы — высокий риск потери денег. ИИ не даёт финансовых рекомендаций.");
    root.addView(warning);button(root,"Назад",panel::dismiss);
    real.setOnCheckedChangeListener((v,checked)->{if(checked)auto.setChecked(false);refresh();});
    auto.setOnCheckedChangeListener((v,checked)->refresh());
    ScrollView scroll=new ScrollView(MainActivity.this);scroll.addView(root);panel.setContentView(scroll);
    panel.setOnDismissListener(d->cancel());
   }
   refresh();panel.show();
   if(panel.getWindow()!=null)panel.getWindow().setLayout(-1,-1);
  }
  Spinner choices(LinearLayout root,String label,String[] values){
   TextView title=new TextView(MainActivity.this);title.setText(label);root.addView(title);
   Spinner spinner=new Spinner(MainActivity.this);spinner.setContentDescription(label);
   ArrayAdapter<String> adapter=new ArrayAdapter<>(MainActivity.this,android.R.layout.simple_spinner_item,values);
   adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
   spinner.setAdapter(adapter);root.addView(spinner);return spinner;
  }
  RadioButton direction(String name){
   RadioButton view=new RadioButton(MainActivity.this);view.setId(android.view.View.generateViewId());
   view.setText(name);directions.addView(view);return view;
  }
  void record(String s){entries.addFirst(s);if(entries.size()>5)entries.removeLast();}
  void refresh(){
   if(panel==null)return;
   boolean ready=!locked&&remaining==0;
   real.setEnabled(ready);asset.setEnabled(ready);expiry.setEnabled(ready);
   amount.setEnabled(ready);up.setEnabled(ready);down.setEnabled(ready);
   auto.setEnabled(ready&&!real.isChecked()&&used<10);
   trade.setEnabled(ready&&balance>0);stop.setEnabled(!locked);
   stop.setText(locked?"Стоп-режим включён":"Стоп-режим");
   info.setText("Учебный баланс: "+balance+" ед. · Автодемо: "+used+"/10"+(remaining>0?" · Осталось: "+remaining:""));
   log.setText("Последние действия\n"+(entries.isEmpty()?"Пока нет действий":android.text.TextUtils.join("\n",entries)));
  }
  void cancel(){
   if(confirm!=null){confirm.dismiss();confirm=null;}
   timer.removeCallbacksAndMessages(null);remaining=0;refresh();
  }
  void ask(){
   if(locked||remaining!=0||confirm!=null)return;
   int parsed;
   try{parsed=Integer.parseInt(amount.getText().toString());}catch(NumberFormatException e){parsed=0;}
   final int value=parsed;
   final boolean automatic=auto.isChecked()&&!real.isChecked();
   int limit=automatic?Math.min(balance,100):balance;
   if(value<1||value>limit){amount.setError("Введите сумму от 1 до "+limit+" ед.");return;}
   int selected=directions.getCheckedRadioButtonId();
   if(selected!=up.getId()&&selected!=down.getId()){
    Toast.makeText(MainActivity.this,"Выберите направление",Toast.LENGTH_SHORT).show();return;
   }
   final int duration=seconds[expiry.getSelectedItemPosition()];
   final int count=automatic?Math.min(3,Math.min(10-used,balance/value)):1;
   if(count<1)return;
   String mode=automatic?"Автодемо":real.isChecked()?"Реал (имитация)":"Демо";
   String entry=mode+": "+asset.getSelectedItem()+" · "+(selected==up.getId()?"Вверх":"Вниз")+" · "+value+" ед. · "+duration+" сек";
   confirm=new AlertDialog.Builder(MainActivity.this).setTitle("Открыть учебную сделку?")
    .setMessage(entry+"\nТолько симуляция, деньги не используются."+(automatic?"\nДемо-серия: "+count+" шт.":""))
    .setNegativeButton("Отмена",null).setPositiveButton("Подтвердить",(dialog,which)->{
     if(locked||!panel.isShowing())return;
     amount.setText("");remaining=count;advance(entry,value,duration,automatic);
    }).create();
   confirm.setOnDismissListener(d->confirm=null);confirm.show();
  }
  void advance(String entry,int value,int duration,boolean automatic){
   if(locked||!panel.isShowing()||remaining<=0||balance<value||(automatic&&used>=10)){cancel();return;}
   balance-=value;remaining--;if(automatic){used++;if(used>=10)auto.setChecked(false);}
   record(entry);refresh();
   if(remaining>0)timer.postDelayed(()->advance(entry,value,duration,automatic),duration*1000L);
  }
 }
}

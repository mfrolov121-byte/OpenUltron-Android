package ru.max.openultron;
import android.content.Context;
import com.google.mediapipe.tasks.genai.llminference.LlmInference;
import java.io.File;
final class LocalBrain implements AutoCloseable {
 private LlmInference engine;
 String ask(Context context,File model,String prompt){if(!model.isFile())throw new IllegalStateException("Сначала импортируйте модель .task");if(engine==null){engine=LlmInference.createFromOptions(context,LlmInference.LlmInferenceOptions.builder().setModelPath(model.getAbsolutePath()).setMaxTokens(1024).build());}return engine.generateResponse(prompt);}
 public void close(){if(engine!=null){engine.close();engine=null;}}
}
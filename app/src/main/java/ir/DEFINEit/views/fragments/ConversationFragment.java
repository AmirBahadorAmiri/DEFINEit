package ir.DEFINEit.views.fragments;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.view.animation.RotateAnimation;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatEditText;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.amirbahadoramiri.logger.Logger;
import com.google.android.material.button.MaterialButton;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import ir.DEFINEit.R;
import ir.DEFINEit.adapters.ConversationAdapter;
import ir.DEFINEit.listener.ResponseListener;
import ir.DEFINEit.models.ConversationModel;
import ir.DEFINEit.tools.language_manager.LanguageManager;
import ir.DEFINEit.tools.translate_manager.TranslateManager;
import ir.DEFINEit.views.activities.ChangeLanguageActivity;
import ir.DEFINEit.views.activities.MainActivity;
import ir.DEFINEit.views.activities.SettingsActivity;
import okhttp3.Response;

public class ConversationFragment extends Fragment {

    public static ConversationFragment conversationFragment;

    AppCompatImageView activity_conversation_settings_btn, activity_conversation_mic_from, activity_conversation_reverse_btn, activity_conversation_send_to;
    AppCompatEditText activity_conversation_edittext;
    MaterialButton activity_conversation_from_btn, activity_conversation_to_btn;
    RecyclerView activity_conversation_recyclerview;
    List<ConversationModel> conversationModelList = new ArrayList<>();
    ConversationAdapter conversationAdapter;
    private float reverseAngle = 0f;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return LayoutInflater.from(container.getContext()).inflate(R.layout.fragment_conversation, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        findViews(view);
        setup(view);
    }

    private void findViews(View view) {
        activity_conversation_settings_btn = view.findViewById(R.id.activity_conversation_settings_btn);
        activity_conversation_mic_from = view.findViewById(R.id.activity_conversation_mic_from);
        activity_conversation_reverse_btn = view.findViewById(R.id.activity_conversation_reverse_btn);
        activity_conversation_send_to = view.findViewById(R.id.activity_conversation_send_to);
        activity_conversation_edittext = view.findViewById(R.id.activity_conversation_edittext);
        activity_conversation_from_btn = view.findViewById(R.id.activity_conversation_from_btn);
        activity_conversation_to_btn = view.findViewById(R.id.activity_conversation_to_btn);
        activity_conversation_recyclerview = view.findViewById(R.id.activity_conversation_recyclerview);
    }

    private void setup(View view) {

        activity_conversation_settings_btn.setOnClickListener(v -> startActivity(new Intent(requireContext(), SettingsActivity.class)));

        activity_conversation_reverse_btn.setOnClickListener(v -> {
            LanguageManager.reverceLanguage(requireContext());
            getLanguages();
            animateReverse();
            animateLanguages();
        });

        activity_conversation_mic_from.setOnClickListener(v ->
                startVoice(LanguageManager.getFromLangaugeCode(requireContext())));

        activity_conversation_to_btn.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), ChangeLanguageActivity.class);
            intent.putExtra("isFrom", false);
            startActivityForResult(intent, 1003);
        });
        activity_conversation_from_btn.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), ChangeLanguageActivity.class);
            intent.putExtra("isFrom", true);
            startActivityForResult(intent, 1003);
//            can be change request code to 1004 for change language
        });

        activity_conversation_send_to.setOnClickListener(v -> {

            String text = Objects.requireNonNull(activity_conversation_edittext.getText()).toString();
            if (text.trim().isEmpty()) return;
            activity_conversation_edittext.setText("");
            String to = LanguageManager.getToLangaugeCode(requireContext());
            String from = LanguageManager.getFromLangaugeCode(requireContext());

            conversationModelList.add(new ConversationModel(text, from, 1));
            conversationAdapter.notifyItemInserted((conversationModelList.size() - 1));

            ConversationModel answer = new ConversationModel("Thinking...", to, 2);
            answer.setTranslationRequest(text, from, to);
            answer.setThinking(true);
            conversationModelList.add(answer);
            int answerPosition = conversationModelList.size() - 1;
            conversationAdapter.notifyItemInserted(answerPosition);
            activity_conversation_recyclerview.scrollToPosition(answerPosition);

            translate(text, from, to, answerPosition);

        });

        conversationAdapter = new ConversationAdapter(conversationModelList, position -> {
            ConversationModel model = conversationModelList.get(position);
            setThinking(position);
            translate(model.getSourceText(), model.getFromLanguage(), model.getToLanguage(), position);
        });
        LinearLayoutManager layoutManager = new LinearLayoutManager(requireContext());
        layoutManager.setReverseLayout(true); // ترتیب معکوس
        layoutManager.setStackFromEnd(true); // شروع از انتها
        activity_conversation_recyclerview.setLayoutManager(layoutManager);
        activity_conversation_recyclerview.setAdapter(conversationAdapter);
        activity_conversation_recyclerview.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                if (dy > 8) {
                    ((MainActivity) requireActivity()).setBottomNavigationVisible(false);
                } else if (dy < -8) {
                    ((MainActivity) requireActivity()).setBottomNavigationVisible(true);
                }
            }
        });
    }

    private void startVoice(String locale) {
        Intent voiceIntent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        voiceIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        voiceIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale);
        try {
            startActivityForResult(voiceIntent, 1002);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(requireContext(), "بسته نرم افزار تشخیص صدا نصب نشده است", Toast.LENGTH_SHORT).show();
        }
    }

    private void setAnswer(int position, String answer, boolean typewriter) {
        ConversationModel model = conversationModelList.get(position);
        model.setText(answer);
        model.setThinking(false);
        if (!isAdded()) return; // the async result may arrive after the user navigated away
        requireActivity().runOnUiThread(() -> {
            if (typewriter)
                conversationAdapter.notifyItemChanged(position, "typewriter");
            else
                conversationAdapter.notifyItemChanged(position);
        });
    }

    private void setThinking(int position) {
        ConversationModel model = conversationModelList.get(position);
        model.setText("Thinking...");
        model.setThinking(true);
        model.setFailed(false);
        conversationAdapter.notifyItemChanged(position);
    }

    private void fail(int position) {
        conversationModelList.get(position).setFailed(true);
        setAnswer(position, "متاسفانه مشکلی در برقراری ارتباط پیش آمد", false);
    }

    private void translate(String text, String fromLanguage, String toLanguage, int answerPosition) {
        ResponseListener responseListener = new ResponseListener() {
            @Override
            public void onSuccess(Response response) {
                try {
                    String body = Objects.requireNonNull(response.body()).string();
                    JSONArray array = new JSONArray(body);
                    JSONArray array_0 = array.getJSONArray(0);
                    StringBuilder translatedText = new StringBuilder();
                    for (int x = 0; x < array_0.length(); x++) {
                        JSONArray dynamic_object = array_0.getJSONArray(x);
                        if (!dynamic_object.isNull(0)) {
                            translatedText.append(dynamic_object.getString(0));
                        }
                    }
                    setAnswer(answerPosition, translatedText.toString(), true);
                } catch (Exception e) {
                    Logger.debug(e);
                    fail(answerPosition);
                }
            }

            @Override
            public void onFailure(Throwable throwable) {
                fail(answerPosition);
            }
        };
        TranslateManager.translateByGoogle(requireContext(), text, fromLanguage, toLanguage, responseListener);
    }

    @Override
    public void onResume() {
        super.onResume();
        getLanguages();
        ((MainActivity) requireActivity()).setBottomNavigationVisible(true);
    }

    private void getLanguages() {
        activity_conversation_from_btn.setText(LanguageManager.getFromLangauge(requireContext()));
        activity_conversation_to_btn.setText(LanguageManager.getToLangauge(requireContext()));
    }

    private void animateReverse() {
        reverseAngle += 180f;
        RotateAnimation animation = new RotateAnimation(reverseAngle - 180f, reverseAngle,
                Animation.RELATIVE_TO_SELF, 0.5f, Animation.RELATIVE_TO_SELF, 0.5f);
        animation.setDuration(300);
        animation.setFillAfter(true);
        activity_conversation_reverse_btn.startAnimation(animation);
    }

    private void animateLanguages() {
        activity_conversation_from_btn.startAnimation(AnimationUtils.loadAnimation(requireContext(), R.anim.language_from));
        activity_conversation_to_btn.startAnimation(AnimationUtils.loadAnimation(requireContext(), R.anim.language_to));
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 1002) {
            if (resultCode == Activity.RESULT_OK && null != data) {
                ArrayList<String> spokenSearch = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                if (spokenSearch != null) {
                    String grabString = spokenSearch.get(0);
                    if (Objects.requireNonNull(activity_conversation_edittext.getText()).toString().equals(""))
                        activity_conversation_edittext.setText(grabString);
                    else {
                        String str = activity_conversation_edittext.getText() + " " + grabString;
                        activity_conversation_edittext.setText(str);
                    }
                    activity_conversation_edittext.setSelection(activity_conversation_edittext.length());
                }
            }
        } else if (requestCode == 1003 && resultCode == 1003) {
            getLanguages();
        }
    }

    public static ConversationFragment getConversationFragment() {
        if (conversationFragment == null) {
            conversationFragment = new ConversationFragment();
            conversationFragment.setArguments(new Bundle());
        }
        return conversationFragment;
    }
}

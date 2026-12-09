package com.example.androidassignments;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

public class MessageFragment extends Fragment {

    public static final String KEY_MESSAGE = "message";
    public static final String KEY_ID = "id";

    // not null on a tablet, null on a phone
    private ChatWindow chatWindow;

    // Android needs a public no-argument constructor to rebuild a fragment (for example after a rotation)
    public MessageFragment() {
    }

    public MessageFragment(ChatWindow chatWindow) {
        this.chatWindow = chatWindow;
    }

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        // after a rotation the fragment is rebuilt without the constructor argument
        if (chatWindow == null && context instanceof ChatWindow) {
            chatWindow = (ChatWindow) context;
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_message_details, container, false);

        Bundle args = getArguments();
        String message = args != null ? args.getString(KEY_MESSAGE, "") : "";
        long id = args != null ? args.getLong(KEY_ID, -1) : -1;

        ((TextView) view.findViewById(R.id.fragmentMessage)).setText(message);
        ((TextView) view.findViewById(R.id.fragmentId)).setText(getString(R.string.message_id, id));

        Button deleteButton = view.findViewById(R.id.deleteButton);
        deleteButton.setOnClickListener(v -> {
            if (chatWindow != null) {
                // tablet: ChatWindow deletes the message, then this fragment removes itself
                chatWindow.deleteMessage(id);
                getParentFragmentManager().beginTransaction().remove(MessageFragment.this).commit();
            } else {
                // phone: send the id back to ChatWindow and close MessageDetails
                Intent data = new Intent();
                data.putExtra(KEY_ID, id);
                requireActivity().setResult(ChatWindow.RESULT_DELETE, data);
                requireActivity().finish();
            }
        });
        return view;
    }
}

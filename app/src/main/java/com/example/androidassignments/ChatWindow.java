package com.example.androidassignments;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.appbar.MaterialToolbar;

import java.util.ArrayList;

public class ChatWindow extends AppCompatActivity {

    protected static final String ACTIVITY_NAME = "ChatWindow";

    // result code sent back by MessageDetails when the user taps "Delete this message"
    public static final int RESULT_DELETE = 100;
    private static final int REQUEST_DETAILS = 10;
    private static final String FRAGMENT_TAG = "MessageFragment";

    private ListView listView;
    private EditText textInput;
    private Button sendButton;
    private final ArrayList<String> chatMessages = new ArrayList<>();
    private SQLiteDatabase db;
    private Cursor cursor;
    private ChatAdapter messageAdapter;
    private boolean isTablet;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_chat_window);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            return insets;
        });

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        ActionBar actionBar = getSupportActionBar();
        if (actionBar != null) {
            actionBar.setDisplayHomeAsUpEnabled(true);
            actionBar.setTitle(R.string.chat_title);
        }

        listView = findViewById(R.id.chatListView);
        textInput = findViewById(R.id.chatEditText);
        sendButton = findViewById(R.id.sendButton);

        // The FrameLayout only exists in the layout-w600dp version of the screen.
        // If it is found we are using the tablet (wide) layout, otherwise the phone layout.
        isTablet = findViewById(R.id.message_frame) != null;

        messageAdapter = new ChatAdapter(this);
        listView.setAdapter(messageAdapter);

        ChatDatabaseHelper dbHelper = new ChatDatabaseHelper(this);
        db = dbHelper.getWritableDatabase();

        loadMessages(true);
        Log.i(ACTIVITY_NAME, "Cursor's  column count =" + cursor.getColumnCount());
        for (int i = 0; i < cursor.getColumnCount(); i++) {
            Log.i(ACTIVITY_NAME, "Column " + i + " name = " + cursor.getColumnName(i));
        }

        // After turning a tablet-layout screen back to the phone layout, a fragment
        // from the wide layout may still be remembered. Remove it.
        if (!isTablet) {
            Fragment old = getSupportFragmentManager().findFragmentByTag(FRAGMENT_TAG);
            if (old != null) {
                getSupportFragmentManager().beginTransaction().remove(old).commit();
            }
        }

        listView.setOnItemClickListener((parent, view, position, id) -> {
            // "id" is the database id returned by ChatAdapter.getItemId(position)
            Bundle bundle = new Bundle();
            bundle.putString(MessageFragment.KEY_MESSAGE, chatMessages.get(position));
            bundle.putLong(MessageFragment.KEY_ID, id);

            if (isTablet) {
                MessageFragment fragment = new MessageFragment(ChatWindow.this);
                fragment.setArguments(bundle);
                getSupportFragmentManager().beginTransaction()
                        .replace(R.id.message_frame, fragment, FRAGMENT_TAG)
                        .commit();
            } else {
                Intent intent = new Intent(ChatWindow.this, MessageDetails.class);
                intent.putExtras(bundle);
                startActivityForResult(intent, REQUEST_DETAILS);
            }
        });

        sendButton.setOnClickListener(v -> {
            String message = textInput.getText().toString().trim();
            if (message.isEmpty()) {
                return;
            }

            ContentValues values = new ContentValues();
            values.put(ChatDatabaseHelper.KEY_MESSAGE, message);
            db.insert(ChatDatabaseHelper.TABLE_NAME, null, values);

            loadMessages(false);
            listView.setSelection(chatMessages.size() - 1);
            textInput.setText("");
        });
    }

    // Reads every message again; the cursor stays open (class variable) so that
    // getItemId() can move it to a position and read the row's database id.
    private void loadMessages(boolean logRows) {
        if (cursor != null) {
            cursor.close();
        }
        cursor = db.query(ChatDatabaseHelper.TABLE_NAME,
                new String[]{ChatDatabaseHelper.KEY_ID, ChatDatabaseHelper.KEY_MESSAGE},
                null, null, null, null, ChatDatabaseHelper.KEY_ID + " ASC");
        int messageIndex = cursor.getColumnIndexOrThrow(ChatDatabaseHelper.KEY_MESSAGE);

        chatMessages.clear();
        cursor.moveToFirst();
        while (!cursor.isAfterLast()) {
            String saved = cursor.getString(messageIndex);
            if (logRows) {
                Log.i(ACTIVITY_NAME, "SQL MESSAGE:" + saved);
            }
            chatMessages.add(saved);
            cursor.moveToNext();
        }
        messageAdapter.notifyDataSetChanged();
    }

    // Called by MessageFragment on a tablet, and by onActivityResult on a phone
    public void deleteMessage(long id) {
        db.delete(ChatDatabaseHelper.TABLE_NAME,
                ChatDatabaseHelper.KEY_ID + "=?",
                new String[]{String.valueOf(id)});
        loadMessages(false);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_DETAILS && resultCode == RESULT_DELETE && data != null) {
            long id = data.getLongExtra(MessageFragment.KEY_ID, -1);
            if (id != -1) {
                deleteMessage(id);
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (cursor != null) {
            cursor.close();
        }
        if (db != null && db.isOpen()) {
            db.close();
        }
    }

    private class ChatAdapter extends ArrayAdapter<String> {

        public ChatAdapter(Context ctx) {
            super(ctx, 0);
        }

        @Override
        public int getCount() {
            return chatMessages.size();
        }

        @Nullable
        @Override
        public String getItem(int position) {
            return chatMessages.get(position);
        }

        // database id of the message at this position
        @Override
        public long getItemId(int position) {
            if (cursor == null || !cursor.moveToPosition(position)) {
                return -1;
            }
            return cursor.getLong(cursor.getColumnIndexOrThrow(ChatDatabaseHelper.KEY_ID));
        }

        @NonNull
        @Override
        public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
            LayoutInflater inflater = ChatWindow.this.getLayoutInflater();
            View result;
            if (position % 2 == 0) {
                result = inflater.inflate(R.layout.chat_row_incoming, parent, false);
            } else {
                result = inflater.inflate(R.layout.chat_row_outgoing, parent, false);
            }
            TextView message = result.findViewById(R.id.message_text);
            message.setText(getItem(position));
            return result;
        }
    }
}
package com.example.androidassignments;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Bundle;
import android.util.Log;
import android.util.Xml;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

@SuppressWarnings("deprecation")
public class WeatherForecast extends AppCompatActivity {

    protected static final String ACTIVITY_NAME = "WeatherForecast";

    // Put your own free OpenWeatherMap key here
    private static final String API_KEY = "3527d2c9ac0f1a6f9f995778e843f187";
    private static final String WEATHER_URL =
            "https://api.openweathermap.org/data/2.5/weather?q=%s,ca&APPID=%s&mode=xml&units=metric";
    private static final String ICON_URL = "https://openweathermap.org/img/wn/%s@2x.png";

    // Pause between progress steps so the progress bar is visible on a fast network
    // (for the video). Set to 0 to switch the pause off.
    private static final long DEMO_DELAY_MS = 800;

    private Spinner citySpinner;
    private ProgressBar progressBar;
    private ImageView currentWeatherImage;
    private TextView currentTemperatureText;
    private TextView minTemperatureText;
    private TextView maxTemperatureText;
    private ForecastQuery forecastQuery;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_weather_forecast);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            int extra = (int) (16 * getResources().getDisplayMetrics().density);
            v.setPadding(bars.left + extra, bars.top + extra, bars.right + extra, bars.bottom + extra);
            return insets;
        });

        citySpinner = findViewById(R.id.citySpinner);
        progressBar = findViewById(R.id.progressBar);
        currentWeatherImage = findViewById(R.id.currentWeatherImage);
        currentTemperatureText = findViewById(R.id.currentTemperature);
        minTemperatureText = findViewById(R.id.minTemperature);
        maxTemperatureText = findViewById(R.id.maxTemperature);

        progressBar.setVisibility(View.VISIBLE);

        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(
                this, R.array.canadian_cities, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        citySpinner.setAdapter(adapter);
        citySpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                startForecast(parent.getItemAtPosition(position).toString());
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                // nothing to do
            }
        });
    }

    private void startForecast(String city) {
        if (forecastQuery != null) {
            forecastQuery.cancel(true);
        }
        forecastQuery = new ForecastQuery();
        forecastQuery.execute(city);
    }

    public boolean fileExistance(String fname) {
        File file = getBaseContext().getFileStreamPath(fname);
        return file.exists();
    }

    private Bitmap downloadImage(String address) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(10000);
        try {
            connection.connect();
            try (InputStream in = connection.getInputStream()) {
                return BitmapFactory.decodeStream(in);
            }
        } finally {
            connection.disconnect();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (forecastQuery != null) {
            forecastQuery.cancel(true);
        }
    }

    private class ForecastQuery extends AsyncTask<String, Integer, String> {

        private String minTemp;
        private String maxTemp;
        private String currentTemp;
        private String iconName;
        private Bitmap weatherPicture;

        private void pause() {
            if (DEMO_DELAY_MS > 0) {
                try {
                    Thread.sleep(DEMO_DELAY_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }

        @Override
        protected void onPreExecute() {
            progressBar.setProgress(0);
            progressBar.setVisibility(View.VISIBLE);
        }

        @Override
        protected String doInBackground(String... args) {
            String city = args[0];
            Log.i(ACTIVITY_NAME, "Getting the weather for " + city);
            HttpURLConnection connection = null;
            try {
                URL url = new URL(String.format(WEATHER_URL, Uri.encode(city), API_KEY));
                connection = (HttpURLConnection) url.openConnection();
                connection.setReadTimeout(10000);
                connection.setConnectTimeout(15000);
                connection.setRequestMethod("GET");
                connection.setDoInput(true);
                connection.connect();

                int code = connection.getResponseCode();
                if (code != HttpURLConnection.HTTP_OK) {
                    Log.e(ACTIVITY_NAME, "The server answered with code " + code);
                    return null;
                }

                try (InputStream in = connection.getInputStream()) {
                    XmlPullParser parser = Xml.newPullParser();
                    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false);
                    parser.setInput(in, null);
                    int eventType;
                    while ((eventType = parser.next()) != XmlPullParser.END_DOCUMENT) {
                        if (isCancelled()) {
                            return null;
                        }
                        if (eventType != XmlPullParser.START_TAG) {
                            continue;
                        }
                        String tag = parser.getName();
                        if ("temperature".equals(tag)) {
                            currentTemp = parser.getAttributeValue(null, "value");
                            pause();
                            publishProgress(25);
                            minTemp = parser.getAttributeValue(null, "min");
                            pause();
                            publishProgress(50);
                            maxTemp = parser.getAttributeValue(null, "max");
                            pause();
                            publishProgress(75);
                        } else if ("weather".equals(tag)) {
                            iconName = parser.getAttributeValue(null, "icon");
                        }
                    }
                }

                if (currentTemp == null || iconName == null) {
                    Log.e(ACTIVITY_NAME, "The XML did not contain the temperature or the icon");
                    return null;
                }

                try {
                    loadImage();
                } catch (IOException e) {
                    Log.e(ACTIVITY_NAME, "Could not get the weather image", e);
                }
                pause();
                publishProgress(100);
                return "done";
            } catch (IOException | XmlPullParserException e) {
                Log.e(ACTIVITY_NAME, "The weather query failed", e);
                return null;
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }

        private void loadImage() throws IOException {
            String fileName = iconName + ".png";
            Log.i(ACTIVITY_NAME, "Looking for the weather image file: " + fileName);
            if (fileExistance(fileName)) {
                Log.i(ACTIVITY_NAME, "Found the image locally, reading it from the file: " + fileName);
                try (FileInputStream fis = openFileInput(fileName)) {
                    weatherPicture = BitmapFactory.decodeStream(fis);
                }
            } else {
                Log.i(ACTIVITY_NAME, "Image not found locally, downloading it: " + fileName);
                weatherPicture = downloadImage(String.format(ICON_URL, iconName));
                if (weatherPicture != null) {
                    try (FileOutputStream outputStream = openFileOutput(fileName, Context.MODE_PRIVATE)) {
                        weatherPicture.compress(Bitmap.CompressFormat.PNG, 80, outputStream);
                        outputStream.flush();
                    }
                }
            }
        }

        @Override
        protected void onProgressUpdate(Integer... values) {
            progressBar.setVisibility(View.VISIBLE);
            progressBar.setProgress(values[0]);
        }

        @Override
        protected void onPostExecute(String result) {
            progressBar.setVisibility(View.INVISIBLE);
            if (result == null) {
                Toast.makeText(WeatherForecast.this, R.string.weather_error, Toast.LENGTH_LONG).show();
                return;
            }
            currentTemperatureText.setText(getString(R.string.current_temp, currentTemp));
            minTemperatureText.setText(getString(R.string.min_temp, minTemp));
            maxTemperatureText.setText(getString(R.string.max_temp, maxTemp));
            if (weatherPicture != null) {
                currentWeatherImage.setImageBitmap(weatherPicture);
            }
        }
    }
}
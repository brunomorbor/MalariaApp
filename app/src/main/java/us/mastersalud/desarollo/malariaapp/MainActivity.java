package us.mastersalud.desarollo.malariaapp;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import org.tensorflow.lite.Interpreter;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.MappedByteBuffer;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;

public class MainActivity extends AppCompatActivity {

    ImageView imageView;
    TextView textResultado;
    Button btnSeleccionar, btnPredecir;

    Bitmap imagenSeleccionada;
    Interpreter interpreter;

    String[] etiquetas = {"Parasitized", "Uninfected"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        imageView = findViewById(R.id.imageView);
        textResultado = findViewById(R.id.textResultado);
        btnSeleccionar = findViewById(R.id.btnSeleccionar);
        btnPredecir = findViewById(R.id.btnPredecir);

        try {
            interpreter = new Interpreter(loadModelFile());
        } catch (Exception e) {
            e.printStackTrace();
        }

        btnSeleccionar.setOnClickListener(v -> abrirGaleria());

        btnPredecir.setOnClickListener(v -> {
            if (imagenSeleccionada != null) {
                predecir(imagenSeleccionada);
            } else {
                textResultado.setText("Selecciona una imagen primero");
            }
        });
    }

    private void abrirGaleria() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("image/*");
        startActivityForResult(intent, 100);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == 100 && resultCode == RESULT_OK && data != null) {
            try {
                InputStream input = getContentResolver().openInputStream(data.getData());
                imagenSeleccionada = BitmapFactory.decodeStream(input);
                imageView.setImageBitmap(imagenSeleccionada);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    private void predecir(Bitmap bitmapOriginal) {

        Bitmap bitmap = Bitmap.createScaledBitmap(bitmapOriginal, 160, 160, true);

        ByteBuffer buffer = ByteBuffer.allocateDirect(4 * 160 * 160 * 3);
        buffer.order(ByteOrder.nativeOrder());
        buffer.rewind();

        for (int y = 0; y < 160; y++) {
            for (int x = 0; x < 160; x++) {
                int pixel = bitmap.getPixel(x, y);

                float r = (((pixel >> 16) & 0xFF) - 127.5f) / 127.5f;
                float g = (((pixel >> 8) & 0xFF) - 127.5f) / 127.5f;
                float b = ((pixel & 0xFF) - 127.5f) / 127.5f;

                buffer.putFloat(r);
                buffer.putFloat(g);
                buffer.putFloat(b);
            }
        }

        float[][] salida = new float[1][2];

        interpreter.run(buffer, salida);

        float parasitized = salida[0][0];
        float uninfected = salida[0][1];

        int indice = parasitized > uninfected ? 0 : 1;

        String texto =
                "Parasitized: " + parasitized +
                        "\nUninfected: " + uninfected +
                        "\nResultado: " + etiquetas[indice];

        textResultado.setText(texto);
    }

    private MappedByteBuffer loadModelFile() throws IOException {
        FileInputStream inputStream =
                new FileInputStream(getAssets().openFd("malaria_model.tflite").getFileDescriptor());
        FileChannel fileChannel = inputStream.getChannel();
        long startOffset = getAssets().openFd("malaria_model.tflite").getStartOffset();
        long declaredLength = getAssets().openFd("malaria_model.tflite").getDeclaredLength();
        return fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength);
    }
}

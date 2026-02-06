package com.example.game;

import android.animation.ObjectAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class MainActivity extends AppCompatActivity {

    private GridLayout moleGrid;
    private TextView scoreText;
    private TextView timerText;
    private TextView comboText;
    private TextView highScoreText;
    private Button startButton;
    
    private List<Button> moleButtons;
    private List<Boolean> moleVisible;
    private List<MoleType> moleTypes;
    private int score = 0;
    private int timeLeft = 60;
    private int combo = 0;
    private int maxCombo = 0;
    private int molesHit = 0;
    private boolean gameRunning = false;
    private Handler gameHandler;
    private Handler timerHandler;
    private Handler comboHandler;
    private Random random;
    private SharedPreferences prefs;
    
    private static final int GRID_SIZE = 3;
    private static final int GAME_DURATION = 60; // seconds
    private static final int BASE_MOLE_SPAWN_INTERVAL = 1000; // milliseconds
    private static final int MIN_MOLE_SPAWN_INTERVAL = 400; // milliseconds
    private static final int BASE_MOLE_DISAPPEAR_TIME = 2500; // milliseconds
    private static final int MIN_MOLE_DISAPPEAR_TIME = 1200; // milliseconds
    private static final int COMBO_TIMEOUT = 2000; // milliseconds
    private static final String PREFS_NAME = "WhackAMolePrefs";
    private static final String KEY_HIGH_SCORE = "high_score";
    
    private int currentSpawnInterval = BASE_MOLE_SPAWN_INTERVAL;
    private int currentDisappearTime = BASE_MOLE_DISAPPEAR_TIME;
    
    enum MoleType {
        NORMAL(1, "🐹", R.drawable.mole_hole_button),
        GOLDEN(5, "⭐", R.drawable.golden_mole_hole),
        BAD(-3, "💀", R.drawable.bad_mole_hole);
        
        final int points;
        final String emoji;
        final int drawableRes;
        
        MoleType(int points, String emoji, int drawableRes) {
            this.points = points;
            this.emoji = emoji;
            this.drawableRes = drawableRes;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        
        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        initializeViews();
        setupMoleGrid();
        setupStartButton();
        loadHighScore();
    }
    
    private void initializeViews() {
        moleGrid = findViewById(R.id.moleGrid);
        scoreText = findViewById(R.id.scoreText);
        timerText = findViewById(R.id.timerText);
        comboText = findViewById(R.id.comboText);
        highScoreText = findViewById(R.id.highScoreText);
        startButton = findViewById(R.id.startButton);
        
        moleButtons = new ArrayList<>();
        moleVisible = new ArrayList<>();
        moleTypes = new ArrayList<>();
        gameHandler = new Handler(Looper.getMainLooper());
        timerHandler = new Handler(Looper.getMainLooper());
        comboHandler = new Handler(Looper.getMainLooper());
        random = new Random();
    }
    
    private void setupMoleGrid() {
        moleGrid.removeAllViews();
        moleButtons.clear();
        moleVisible.clear();
        moleTypes.clear();
        
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int buttonSize = (screenWidth - 64) / GRID_SIZE;
        
        for (int i = 0; i < GRID_SIZE * GRID_SIZE; i++) {
            Button moleButton = new Button(this);
            moleButton.setLayoutParams(new GridLayout.LayoutParams(
                GridLayout.spec(i / GRID_SIZE, 1f),
                GridLayout.spec(i % GRID_SIZE, 1f)
            ));
            moleButton.setMinWidth(buttonSize);
            moleButton.setMinHeight(buttonSize);
            moleButton.setBackgroundResource(R.drawable.hole);
            moleButton.setScaleX(0f);
            moleButton.setScaleY(0f);
            moleButton.setAlpha(0f);
            moleButton.setTextColor(getColor(R.color.white));
            
            final int index = i;
            moleButton.setOnClickListener(v -> whackMole(index));
            
            moleGrid.addView(moleButton);
            moleButtons.add(moleButton);
            moleVisible.add(false);
            moleTypes.add(MoleType.NORMAL);
        }
    }
    
    private void setupStartButton() {
        startButton.setOnClickListener(v -> {
            if (!gameRunning) {
                startGame();
            } else {
                resetGame();
            }
        });
    }
    
    private void loadHighScore() {
        int highScore = prefs.getInt(KEY_HIGH_SCORE, 0);
        highScoreText.setText(String.valueOf(highScore));
    }
    
    private boolean saveHighScore(int score) {
        int currentHigh = prefs.getInt(KEY_HIGH_SCORE, 0);
        if (score > currentHigh) {
            prefs.edit().putInt(KEY_HIGH_SCORE, score).apply();
            highScoreText.setText(String.valueOf(score));
            return true;
        }
        return false;
    }
    
    private void startGame() {
        gameRunning = true;
        score = 0;
        timeLeft = GAME_DURATION;
        combo = 0;
        maxCombo = 0;
        molesHit = 0;
        currentSpawnInterval = BASE_MOLE_SPAWN_INTERVAL;
        currentDisappearTime = BASE_MOLE_DISAPPEAR_TIME;
        
        scoreText.setText(String.valueOf(score));
        timerText.setText(String.valueOf(timeLeft));
        comboText.setVisibility(View.GONE);
        startButton.setText(getString(R.string.reset_game));
        
        // Start timer
        timerHandler.postDelayed(timerRunnable, 1000);
        
        // Start spawning moles
        gameHandler.postDelayed(moleSpawnRunnable, currentSpawnInterval);
    }
    
    private void resetGame() {
        gameRunning = false;
        gameHandler.removeCallbacksAndMessages(null);
        timerHandler.removeCallbacksAndMessages(null);
        comboHandler.removeCallbacksAndMessages(null);
        
        // Hide all moles
        for (int i = 0; i < moleButtons.size(); i++) {
            hideMole(i);
        }
        
        score = 0;
        timeLeft = GAME_DURATION;
        combo = 0;
        scoreText.setText(String.valueOf(score));
        timerText.setText(String.valueOf(timeLeft));
        comboText.setVisibility(View.GONE);
        startButton.setText(getString(R.string.start_game));
    }
    
    private Runnable timerRunnable = new Runnable() {
        @Override
        public void run() {
            if (gameRunning && timeLeft > 0) {
                timeLeft--;
                timerText.setText(String.valueOf(timeLeft));
                
                // Increase difficulty over time
                float progress = 1f - (timeLeft / (float) GAME_DURATION);
                currentSpawnInterval = (int) (BASE_MOLE_SPAWN_INTERVAL - 
                    (BASE_MOLE_SPAWN_INTERVAL - MIN_MOLE_SPAWN_INTERVAL) * progress);
                currentDisappearTime = (int) (BASE_MOLE_DISAPPEAR_TIME - 
                    (BASE_MOLE_DISAPPEAR_TIME - MIN_MOLE_DISAPPEAR_TIME) * progress);
                
                timerHandler.postDelayed(this, 1000);
            } else if (timeLeft <= 0) {
                endGame();
            }
        }
    };
    
    private Runnable moleSpawnRunnable = new Runnable() {
        @Override
        public void run() {
            if (gameRunning) {
                spawnRandomMole();
                gameHandler.postDelayed(this, currentSpawnInterval);
            }
        }
    };
    
    private void spawnRandomMole() {
        List<Integer> emptyHoles = new ArrayList<>();
        for (int i = 0; i < moleVisible.size(); i++) {
            if (!moleVisible.get(i)) {
                emptyHoles.add(i);
            }
        }
        
        if (!emptyHoles.isEmpty()) {
            int randomIndex = emptyHoles.get(random.nextInt(emptyHoles.size()));
            
            // Determine mole type (70% normal, 20% golden, 10% bad)
            MoleType type;
            int rand = random.nextInt(100);
            if (rand < 70) {
                type = MoleType.NORMAL;
            } else if (rand < 90) {
                type = MoleType.GOLDEN;
            } else {
                type = MoleType.BAD;
            }
            
            showMole(randomIndex, type);
            
            // Auto-hide after some time
            gameHandler.postDelayed(() -> {
                if (moleVisible.get(randomIndex)) {
                    hideMole(randomIndex);
                    // Reset combo if mole disappears without being hit
                    resetCombo();
                }
            }, currentDisappearTime);
        }
    }
    
    private void showMole(int index, MoleType type) {
        if (index >= 0 && index < moleButtons.size()) {
            moleVisible.set(index, true);
            moleTypes.set(index, type);
            Button button = moleButtons.get(index);
            button.setBackgroundResource(type.drawableRes);
            button.setText(type.emoji);
            button.setTextSize(40);
            
            // Animate mole appearance
            button.setScaleX(0f);
            button.setScaleY(0f);
            button.setAlpha(0f);
            button.animate()
                .scaleX(1f)
                .scaleY(1f)
                .alpha(1f)
                .setDuration(300)
                .start();
        }
    }
    
    private void hideMole(int index) {
        if (index >= 0 && index < moleButtons.size()) {
            moleVisible.set(index, false);
            Button button = moleButtons.get(index);
            button.setBackgroundResource(R.drawable.hole);
            button.setText("");
            
            // Animate mole disappearance
            button.animate()
                .scaleX(0f)
                .scaleY(0f)
                .alpha(0f)
                .setDuration(200)
                .start();
        }
    }
    
    private void whackMole(int index) {
        if (gameRunning && index >= 0 && index < moleVisible.size() && moleVisible.get(index)) {
            MoleType type = moleTypes.get(index);
            int points = type.points;
            
            // Apply combo multiplier (only for positive points)
            if (points > 0) {
                combo++;
                if (combo > maxCombo) {
                    maxCombo = combo;
                }
                updateComboDisplay();
                resetComboTimer();
            } else {
                // Bad mole resets combo
                resetCombo();
            }
            
            // Calculate final points with combo
            int finalPoints = points > 0 ? points * combo : points;
            score += finalPoints;
            if (score < 0) score = 0; // Prevent negative score
            
            if (points > 0) {
                molesHit++;
            }
            
            scoreText.setText(String.valueOf(score));
            
            // Show points feedback
            showPointsFeedback(moleButtons.get(index), finalPoints, type);
            
            // Animate whack
            Button button = moleButtons.get(index);
            ObjectAnimator scaleX = ObjectAnimator.ofFloat(button, "scaleX", 1f, 0.3f, 1f);
            ObjectAnimator scaleY = ObjectAnimator.ofFloat(button, "scaleY", 1f, 0.3f, 1f);
            scaleX.setDuration(200);
            scaleY.setDuration(200);
            scaleX.start();
            scaleY.start();
            
            hideMole(index);
        }
    }
    
    private void updateComboDisplay() {
        if (combo > 1) {
            comboText.setText("x" + combo);
            comboText.setVisibility(View.VISIBLE);
            
            // Animate combo text
            comboText.setScaleX(1.5f);
            comboText.setScaleY(1.5f);
            comboText.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(200)
                .start();
        } else {
            comboText.setVisibility(View.GONE);
        }
    }
    
    private void resetCombo() {
        combo = 0;
        comboText.setVisibility(View.GONE);
    }
    
    private void resetComboTimer() {
        comboHandler.removeCallbacksAndMessages(null);
        comboHandler.postDelayed(() -> resetCombo(), COMBO_TIMEOUT);
    }
    
    private void showPointsFeedback(Button button, int points, MoleType type) {
        TextView feedback = new TextView(this);
        feedback.setText((points > 0 ? "+" : "") + points);
        feedback.setTextSize(24);
        feedback.setTextColor(type == MoleType.GOLDEN ? getColor(R.color.golden_mole) : 
                             type == MoleType.BAD ? getColor(R.color.bad_mole) : 
                             getColor(R.color.combo_color));
        feedback.setX(button.getX() + button.getWidth() / 2f - 50);
        feedback.setY(button.getY());
        feedback.setAlpha(1f);
        
        ((androidx.constraintlayout.widget.ConstraintLayout) findViewById(R.id.main)).addView(feedback);
        
        feedback.animate()
            .translationY(feedback.getY() - 100)
            .alpha(0f)
            .setDuration(1000)
            .withEndAction(() -> {
                ((androidx.constraintlayout.widget.ConstraintLayout) findViewById(R.id.main)).removeView(feedback);
            })
            .start();
    }
    
    private void endGame() {
        gameRunning = false;
        gameHandler.removeCallbacksAndMessages(null);
        timerHandler.removeCallbacksAndMessages(null);
        comboHandler.removeCallbacksAndMessages(null);
        
        // Hide all moles
        for (int i = 0; i < moleButtons.size(); i++) {
            hideMole(i);
        }
        
        startButton.setText(getString(R.string.start_game));
        
        // Check for new high score
        boolean newHighScore = saveHighScore(score);
        
        // Show game over dialog
        showGameOverDialog(newHighScore);
    }
    
    private void showGameOverDialog(boolean newHighScore) {
        String message = String.format(getString(R.string.final_score), score) + "\n\n" +
                        String.format(getString(R.string.moles_hit), molesHit) + "\n" +
                        String.format(getString(R.string.combo_max), maxCombo);
        
        if (newHighScore) {
            message = getString(R.string.new_high_score) + "\n\n" + message;
        }
        
        new AlertDialog.Builder(this)
            .setTitle(getString(R.string.game_over))
            .setMessage(message)
            .setPositiveButton(getString(R.string.play_again), (dialog, which) -> {
                resetGame();
            })
            .setNegativeButton("Close", (dialog, which) -> {
                dialog.dismiss();
            })
            .setCancelable(false)
            .show();
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (gameHandler != null) {
            gameHandler.removeCallbacksAndMessages(null);
        }
        if (timerHandler != null) {
            timerHandler.removeCallbacksAndMessages(null);
        }
        if (comboHandler != null) {
            comboHandler.removeCallbacksAndMessages(null);
        }
    }
}

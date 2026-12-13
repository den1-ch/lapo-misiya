# Правила R8 / ProGuard для «Лапо-Місія» (PawReading)

# 1. Збереження кастомних View (інстанціюються через XML LayoutInflater та рефлексію)
-keep public class com.reading.pawreading.ui.view.** extends android.view.View {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
    public void set*(...);
    public *** get*();
}

# 2. Внутрішні enum/інтерфейси кастомних View (ConfettiView.Theme, FoilBalloonView.Shape тощо)
-keep class com.reading.pawreading.ui.view.**$* { *; }

# 3. Збереження властивостей для ObjectAnimator
-keepclassmembers class * extends android.view.View {
    void set*(***);
    *** get*();
}

# 4. Lottie (буде видалено у Сесії 2C після заміни на нативний ObjectAnimator)
-keep class com.airbnb.lottie.** { *; }
-dontwarn javax.annotation.Nullable

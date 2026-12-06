# Add project specific ProGuard rules here.

-keep public class * extends android.inputmethodservice.InputMethodService {
    public *;
}

-keep public class com.example.RGBKeyboardService {
    public *;
}

-keep public class com.example.MainActivity {
    public *;
}

-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

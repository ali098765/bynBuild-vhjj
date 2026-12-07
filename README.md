# مترجم — مشروع أندرويد جديد

مشروع مستقل جديد، بدون Gemini.

## ما الذي تنفذه هذه النسخة؟
- تطبيق أندرويد بسيط باسم «مترجم».
- يطلب إذن مشاركة الشاشة/الصوت من أندرويد ثم يلتقط صوت تشغيل التطبيقات عبر `AudioPlaybackCapture`، وليس من الميكروفون.
- يعرض مؤشر مستوى الصوت للتأكد من وصول صوت النظام.
- لا يسجل الصوت في ملف.

## حدود النسخة الحالية (بوضوح)
هذه **نسخة اختبار التقاط صوت الجهاز فقط** وليست دبلجة نهائية:
- لم يُدمج بعد محرك تعرف كلام عربي يعمل على PCM الملتقط.
- لم تُدمج ترجمة النص إلى الفصحى ضمن خط الصوت.
- لم تُدمج دبلجة TTS نسائية أو النافذة العائمة.
- بعض التطبيقات/المحتويات المحمية أو التي تمنع التقاط التشغيل لن يظهر صوتها.
- يظل التطبيق مفتوحاً أثناء اختبار الالتقاط.

## البناء
GitHub Actions يبني APK تجريبياً عند رفع المستودع وتشغيل workflow.

### GitHub Actions build fix
The workflow installs explicit Android SDK packages (`platform-tools`, `platforms;android-35`, and `build-tools;35.0.0`) using the runner's `sdkmanager`. It does not call `android-actions/setup-android@v3`, which may fail while resolving the removed legacy `tools` package.

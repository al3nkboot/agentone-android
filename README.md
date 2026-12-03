# AgentOne for Android

عميل Android خفيف للمحادثة مع واجهات API المتوافقة مع OpenAI.<br>
A lightweight Android chat client for OpenAI-compatible APIs.

[العربية](#العربية) · [English](#english) · [تحميل أحدث إصدار / Download latest release](https://github.com/al3nkboot/agentone-android/releases/latest)

# العربية

<div dir="rtl">

## ما هو AgentOne؟

AgentOne هو عميل محادثة خفيف لنظام Android يعمل مع واجهات برمجة تطبيقات إكمال المحادثات المتوافقة مع OpenAI، مثل OpenRouter. وهو مكتوب بلغة Kotlin باستخدام Jetpack Compose وMaterial 3، واسم الحزمة هو `com.midroid.agentone`.

## الميزات

- حفظ المحادثات محليًا باستخدام Room.
- بث الردود عبر SSE مع إمكانية إيقاف البث.
- عرض الردود بتنسيق Markdown، ونسخها، وإعادة توليدها.
- اختيار النموذج، وتخصيص تعليمات النظام والحد الأقصى للرموز.
- اختبار الاتصال بالخدمة.
- دعم العربية مع اتجاه RTL والإنجليزية، والوضعين الداكن والفاتح.
- تخزين مفتاح API على الجهاز فقط، مع تعطيل النسخ الاحتياطي (`allowBackup` = false).

## لقطات الشاشة

| المحادثة | الإعدادات |
| --- | --- |
| ![المحادثة بالعربية](docs/screenshots/com.midroid.agentone.ScreenshotTest.chatScreen_ar_light.png) | ![الإعدادات بالعربية](docs/screenshots/com.midroid.agentone.ScreenshotTest.settingsScreen_ar_light.png) |
| ![حول التطبيق](docs/screenshots/com.midroid.agentone.ScreenshotTest.aboutScreen_ar_light.png) | ![اختيار النموذج](docs/screenshots/com.midroid.agentone.ScreenshotTest.modelPicker_ar_light.png) |

## التنزيل والمتطلبات

- [تنزيل أحدث إصدار من GitHub Releases](https://github.com/al3nkboot/agentone-android/releases/latest).
- يتطلب Android 7.0 (API 24) أو أحدث.
- يحتاج المستخدم إلى توفير مفتاح API خاص به لخدمة متوافقة.
- التطبيق غير متاح على Google Play؛ ويُوزع من GitHub.

## الاعتمادات

يستند هذا المشروع إلى [AgentOne](https://github.com/The-Best-Codes/agent-one) الأصلي من The-Best-Codes. تطبيق Android هذا إعادة تنفيذ أصلية مستقلة، وليس تطبيق Tauri الأصلي لسطح المكتب.

## الترخيص والمصدر

هذا المشروع مرخص بموجب GNU Affero General Public License v3.0 (AGPL-3.0). راجع ملف [LICENSE](LICENSE) للاطلاع على النص الكامل.

المصدر: [github.com/al3nkboot/agentone-android](https://github.com/al3nkboot/agentone-android)

## الدعم

لدعم المشروع: [paypal.me/Midroid5G](https://paypal.me/Midroid5G)<br>
المطور: [@midroid5G](https://github.com/midroid5G)


</div>

# English

## What is AgentOne?

AgentOne is a lightweight Android chat client for OpenAI-compatible chat-completion APIs, such as OpenRouter. It is written in Kotlin with Jetpack Compose and Material 3. The package name is `com.midroid.agentone`.

## Features

- Conversations saved locally with Room.
- SSE response streaming with stop support.
- Markdown replies, copy, and regenerate.
- Model picker, custom system prompt, and max tokens.
- Connection testing.
- Arabic with RTL and English, plus dark and light themes.
- API key stored only on the device, with backup disabled (`allowBackup` is false).

## Screenshots

| Chat | Settings |
| --- | --- |
| ![Arabic chat](docs/screenshots/com.midroid.agentone.ScreenshotTest.chatScreen_ar_light.png) | ![Arabic settings](docs/screenshots/com.midroid.agentone.ScreenshotTest.settingsScreen_ar_light.png) |
| ![About screen](docs/screenshots/com.midroid.agentone.ScreenshotTest.aboutScreen_ar_light.png) | ![Model picker](docs/screenshots/com.midroid.agentone.ScreenshotTest.modelPicker_ar_light.png) |

## Download and requirements

- [Download the latest release from GitHub Releases](https://github.com/al3nkboot/agentone-android/releases/latest).
- Requires Android 7.0 (API 24) or later.
- You must supply your own API key for a compatible service.
- Not available on Google Play; distributed from GitHub.

## Credits

This project is based on the original [AgentOne](https://github.com/The-Best-Codes/agent-one) by The-Best-Codes. This Android app is an independent native port, not the original Tauri desktop app.

## License and source

This project is licensed under the GNU Affero General Public License v3.0 (AGPL-3.0). See [LICENSE](LICENSE) for the full license text.

Source: [github.com/al3nkboot/agentone-android](https://github.com/al3nkboot/agentone-android)

## Support

Support the project: [paypal.me/Midroid5G](https://paypal.me/Midroid5G)<br>
Developer: [@midroid5G](https://github.com/midroid5G)

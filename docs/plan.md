# ארכיטקטורה

| שכבה | איפה | מה |
|---|---|---|
| תוכן | `content/*.json` | מנהגים, זמנים, כל הטקסטים והמיקרו קופי |
| מסכים משותפים | `ui/` | Compose Multiplatform: שני המסכים, פעם אחת לשתי הפלטפורמות |
| עיצוב | `themes/<id>/` | צבעים, משבצות, גל, פינות, גופן, דמויות |
| אנדרואיד | `android/` | Kotlin, Compose; ווידג'ט RemoteViews עם Chronometer; SharedPreferences |
| אייפון | `ios/` | SwiftUI, WidgetKit, AppIntents, Live Activity |

**החלפת עיצוב:** משנים רק את `themes/` ואת `content/`. `scripts/check-theme.sh` מפיל בנייה על צבע שכתוב בקוד.

## החלטות
- המסכים משותפים; ווידג'ט, Live Activity, טיימר והתראות נייטיב (אין להם גרסה משותפת).
- RemoteViews ולא Glance: ל-Glance אין ספירה חיה. SharedPreferences מספיק, בלי DataStore.
- `android/debug.keystore` פומבי בכוונה, כדי שכל בנייה תעדכן את הקודמת. לא לשימוש בחנות.
- אייפון: חתימה ad-hoc ב-CI רק כדי לשאת את ה-App Group לכלי ההתקנה. אם לא נחתם, לווידג'ט יש מצב משלו.

## לבדוק בטלפון
- האם Sideloadly בחשבון חינמי חותם את ה-App Group.
- Live Activity ו-Dynamic Island, ובספירה של 6 שעות.
- התראת הסוף כשהאפליקציה סגורה, ואחרי הפעלה מחדש.

## ידוע
- בווידג'ט המילוי זז כל 5 דקות; הספרות חיות.
- ספרות הספירה בווידג'ט אנדרואיד בגופן המערכת.

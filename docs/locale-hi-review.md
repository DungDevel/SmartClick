# Hindi (hi) Translation Review Notes

This document lists translated strings for Hindi (Devanagari script), highlighting items with medium/low certainty and strings inside fixed-size UI elements (54dp buttons, chips, tabs) that may risk text truncation or layout adjustment.

## 1. Strings in Fixed-Size / Constraint Elements (Buttons, Chips, Tabs)
| String Key | English | Hindi Translation | Certainty | Notes / Risk of Truncation |
| :--- | :--- | :--- | :--- | :--- |
| `vol` | VOL | VOL | High | Kept as standard abbreviation or "आवाज़" in longer UI, but short label `VOL` is standard on remote buttons. |
| `ch` | CH | CH | High | Kept as standard abbreviation `CH` on channel stepper button. |
| `shot` | Shot | शॉट | Medium | Short capture label; fits well in chip/button. |
| `config` | Config | कॉन्फ़िग | Medium | Abbreviated settings/config term; verify fit in compact layout. |
| `tab_remote` | Remote | रिमोट | High | Primary tab title; short and clear. |
| `tab_channels` | Channels | चैनल | High | Primary tab title; clean Devanagari script. |
| `tab_cast` | Cast | कास्ट | High | Short tab title. |
| `tab_settings` | Settings | सेटिंग्ज़ | High | Tab title; uses common Devanagari loanword for settings. |
| `tab_apps` | Apps | ऐप्स | High | Tab title; very short. |
| `back` | Back | पीछे | High | Navigation button label. |
| `go` | Go | जाएं | High | Action button label. |
| `stop` | Stop | रोकें | High | Action button label. |
| `exit` | Exit | बाहर निकलें | Medium | Slightly longer phrase in Devanagari; verify button width. |
| `skip` | Skip | छोड़ें | High | Short action button. |
| `continue_btn` | Continue | जारी रखें | High | Onboarding/dialog action button. |
| `try_again` | Try Again | पुनः प्रयास करें | Medium | Two words; check button fit on error dialogs. |

## 2. Medium / Low Certainty Translations & Context Notes
| String Key | English | Hindi Translation | Certainty | Reason / Context |
| :--- | :--- | :--- | :--- | :--- |
| `universal_remote_subtitle` | The Ultimate Universal Remote | परम सार्वभौमिक रिमोट | Medium | "परम सार्वभौमिक" captures "Ultimate Universal", but native users might prefer simpler phrasing like "सर्वश्रेष्ठ यूनिवर्सल रिमोट". |
| `voice_unrecognized` | Voice command not recognized | आवाज़ कमांड पहचानी नहीं गई | Medium | Technical voice recognition error message; verify natural phrasing in conversational voice contexts. |
| `screenshot_black_warning` | The image looks almost black; protected content may be hidden. | छवि लगभग काली दिखती है; सुरक्षित सामग्री छिपी हो सकती है। | Medium | Technical warning regarding DRM/protected content in screenshots; native phrasing review recommended. |
| `billing_error_developer` | Developer configuration error (License Tester) | डेवलपर कॉन्फ़िगरेशन त्रुटि | Low | Billing/developer error message; technical terms kept as loanwords (डेवलपर, कॉन्फ़िगरेशन) which may need refinement for Indian Play Billing contexts. |
| `support_email_device_details` | Brand: %1$s; Protocol: %2$s | ब्रांड: %1$s; प्रोटोकॉल: %2$s | Medium | Device diagnostics metadata string sent in support emails. |

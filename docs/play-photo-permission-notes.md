# Play Store Photo and Video Permission Notes

## Overview
This document outlines the usage of photo and video permissions (`READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_MEDIA_VISUAL_USER_SELECTED`, `READ_EXTERNAL_STORAGE`) in SmartClick for the media casting feature.

## 1. Purpose & Functionality
- **Permission Usage**: SmartClick requests permission to read local photos and videos stored on the device exclusively for displaying a thumbnail gallery on the Cast screen. This allows users to browse and select media items to cast to their connected TV.
- **Where Requested**: The permission is requested on-demand only within the Cast screen when the user taps "Grant Access" or attempts to load the media library. It is never requested on app startup or in unrelated features.
- **Data Privacy**: All scanned photos and videos remain strictly local on the user's device. Media files and thumbnails **never** leave the device unless the user explicitly initiates a cast transmission to their connected TV over the local Wi-Fi network.
- **Fallback Mechanism**: If permission is denied, permanently denied, or partially granted, the system provides a Photo Picker fallback button ("Choose via Photo Picker") allowing users to select specific media without granting full storage permission.

## 2. Actions Required by Project Owner
Before submitting the application to the Google Play Store, the project owner must complete the following steps:
1. **Google Play Console Declaration**:
   - Complete the **Permissions declaration form** in the Play Console for `READ_MEDIA_IMAGES` and `READ_MEDIA_VIDEO`.
   - Declare the core functionality: The app is a universal TV remote and media casting tool that uses photo/video permissions to let users select local media files to cast to smart TVs.
   - Provide a demonstration video showing the permission prompt and the casting feature in action if required by Play Console policy reviewers.
2. **Privacy Policy Update**:
   - Update the online Privacy Policy referenced in the Play Console listing to explicitly state how local photo and video metadata/URIs are accessed solely for local display and casting to TVs, and that data is not shared with third parties or stored on external servers.
3. **Data Safety Section**:
   - Complete the Data Safety questionnaire in the Google Play Console, declaring that photos/videos are accessed locally on device and not collected or transmitted off-device (except transient local casting to the user's TV over local network).

*Disclaimer: Compliance with Google Play policies depends on review guidelines and final declarations. Google Play approval is not guaranteed.*

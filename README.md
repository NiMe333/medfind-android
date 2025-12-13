# MedFind 🏥

**MedFind** is a mobile Android application that helps users quickly find the nearest healthcare center or clinic based on their current location. It also provides a complete overview of healthcare institutions, including available services, essential information, and map-based navigation.

This project was developed as part of a school assignment and follows all required technical guidelines and best practices.

---

## 📌 Features

- Location-based search for nearby healthcare institutions
- List view of all healthcare facilities
- Add, edit, and delete healthcare institutions
- Detailed view of each institution (services, contact info, working hours)
- Map integration with markers and navigation
- Notifications that open relevant parts of the application
- Clean and user-friendly interface with light and dark mode

---

## 🧱 Architecture

The application follows the **Single Activity Architecture** pattern:
- One main activity (`MainActivity`)
- Multiple fragments:
  - Institution list
  - Add / Edit institution
  - Institution details
  - Map view

The same fragment is reused for both adding and editing data.

---

## 🖼️ User Interface

- RecyclerView-based institution list
- Detailed institution screen
- Interactive map with location markers
- Material design principles
- Light and dark theme support

---

## 🛠️ Tech Stack

- **Language:** Kotlin
- **Platform:** Android
- **UI:** ConstraintLayout, ViewBinding, RecyclerView
- **Data storage:** SharedPreferences, Gson
- **Maps:** Google Maps / OpenStreetMap
- **Notifications:** Android Notifications API

---

## 🚀 Getting Started

### Prerequisites
- Android Studio
- Android device or emulator
- Internet connection (for maps)

### Installation

1. Clone the repository:
   ```bash
   git clone https://github.com/2-letnik-VS-2025-2026/upora-my-second-app-NiMe333.git

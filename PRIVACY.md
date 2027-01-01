# Privacy Policy for Doomus Launcher

Effective date: 2027-01-01

Doomus Launcher is an open-source Android home screen launcher built with privacy first.

## Data Collection

Doomus Launcher **does not collect, store, transmit, sell, or share any personal data**.

- No analytics, telemetry, crash reporting, or advertising SDKs are included.
- The app does not request internet access (`INTERNET` permission is not declared).
- All layout data (dock order, groups, desktop placements, appearance settings, and custom icon choices) is stored locally on your device using Android DataStore.
- Backup export and import use Android's Storage Access Framework (SAF) and write or read only the file you explicitly choose.

## Permissions Used

- **`QUERY_ALL_PACKAGES`**: Required by Android home screen launchers to list, search, launch, and detect installed applications and icon packs on your device. This information never leaves your device.
- **`REQUEST_DELETE_PACKAGES`**: Used only when you explicitly choose **Uninstall** from an app's context menu.
- **`EXPAND_STATUS_BAR`**: Used only to expand the system notification shade when you swipe down on the desktop.

## Contact

For questions or privacy inquiries, please open an issue at https://github.com/jgermade/doomus-launcher/issues.

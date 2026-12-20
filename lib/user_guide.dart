// User Guide (manual) — the only bilingual part of Aaral.
// The rest of the app UI stays English; the guide can be read in
// Bangla or English, and the choice is remembered (native prefs,
// via the channel in main.dart). The guide is only reachable from
// Settings inside the real vault: it explains the decoy vault and
// recovery key, so a decoy session must never show it.

import 'package:material_ui/material_ui.dart';

const _kBg = Color(0xFF0B0F1A);
const _kSurface = Color(0xFF151C2E);
const _kAccent = Color(0xFFE3B778);
const _kText = Color(0xFFF2F4FA);
const _kMuted = Color(0xFF9AA7C2);
const _kBorder = Color(0xFF273354);

class GuideChapter {
  final String title;
  final String body;
  const GuideChapter(this.title, this.body);
}

class UserGuideScreen extends StatefulWidget {
  /// 'bn' or 'en'
  final String initialLanguage;
  final Future<void> Function(String language) onLanguageChanged;

  const UserGuideScreen({
    super.key,
    required this.initialLanguage,
    required this.onLanguageChanged,
  });

  @override
  State<UserGuideScreen> createState() => _UserGuideScreenState();
}

class _UserGuideScreenState extends State<UserGuideScreen> {
  late String _language;

  @override
  void initState() {
    super.initState();
    _language = widget.initialLanguage == 'en' ? 'en' : 'bn';
  }

  Future<void> _setLanguage(String language) async {
    if (language == _language) return;
    setState(() => _language = language);
    await widget.onLanguageChanged(language);
  }

  @override
  Widget build(BuildContext context) {
    final bangla = _language == 'bn';
    final chapters = bangla ? guideChaptersBn : guideChaptersEn;
    return Scaffold(
      backgroundColor: _kBg,
      appBar: AppBar(
        backgroundColor: _kBg,
        foregroundColor: _kText,
        title: Text(bangla ? 'ব্যবহার নির্দেশিকা' : 'User Guide'),
      ),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(16, 14, 16, 32),
        children: [
          // Language picker: বাংলা / English. The choice is saved.
          Center(
            child: SegmentedButton<String>(
              segments: const [
                ButtonSegment(value: 'bn', label: Text('বাংলা')),
                ButtonSegment(value: 'en', label: Text('English')),
              ],
              selected: {_language},
              onSelectionChanged: (selection) => _setLanguage(selection.first),
            ),
          ),
          const SizedBox(height: 14),
          Text(
            bangla
                ? 'আড়াল (Aaral) ব্যবহারের সহজ নির্দেশিকা। যেকোনো '
                      'অধ্যায়ে ট্যাপ করলে বিস্তারিত খুলবে।'
                : 'A simple guide to using Aaral. Tap any chapter to '
                      'open it.',
            textAlign: TextAlign.center,
            style: const TextStyle(
              color: _kMuted,
              fontSize: 13.5,
              height: 1.45,
            ),
          ),
          const SizedBox(height: 16),
          for (var i = 0; i < chapters.length; i++) ...[
            Card(
              color: _kSurface,
              clipBehavior: Clip.antiAlias,
              child: ExpansionTile(
                initiallyExpanded: i == 0,
                iconColor: _kAccent,
                collapsedIconColor: _kMuted,
                shape: const Border(),
                collapsedShape: const Border(),
                title: Text(
                  '${i + 1}. ${chapters[i].title}',
                  style: const TextStyle(
                    color: _kText,
                    fontSize: 15.5,
                    fontWeight: FontWeight.w700,
                  ),
                ),
                children: [
                  Padding(
                    padding: const EdgeInsets.fromLTRB(16, 0, 16, 18),
                    child: Align(
                      alignment: Alignment.centerLeft,
                      child: Text(
                        chapters[i].body,
                        style: const TextStyle(
                          color: _kText,
                          fontSize: 14.5,
                          height: 1.65,
                        ),
                      ),
                    ),
                  ),
                ],
              ),
            ),
            const SizedBox(height: 10),
          ],
          const SizedBox(height: 8),
          const Divider(color: _kBorder),
          const SizedBox(height: 14),
          const Center(
            child: Text(
              'Developed by AH Rasel',
              style: TextStyle(
                color: _kAccent,
                fontSize: 14.5,
                fontWeight: FontWeight.w700,
              ),
            ),
          ),
        ],
      ),
    );
  }
}

// ---------------------------------------------------------------------------
// Manual content. Both languages carry the same 12 chapters, in the
// same order. Keep them in sync when editing.
// ---------------------------------------------------------------------------

const guideChaptersEn = <GuideChapter>[
  GuideChapter(
    'Getting started & your PIN',
    '1. Open Aaral for the first time and create a 6-digit PIN. '
        'Enter it twice to confirm.\n'
        '2. This PIN unlocks your vault every time. Choose one you '
        'will remember but others cannot guess — not your birth year '
        'or 123456.\n'
        '3. After 5 wrong PINs in a row, Aaral makes you wait before '
        'trying again, and the wait grows each time. This slows down '
        'anyone guessing your PIN.\n'
        '4. To change your PIN later: Settings → Change PIN.\n'
        '5. Never share your PIN with anyone.',
  ),
  GuideChapter(
    'Locking files (hiding them)',
    '1. Open the Photos, Videos or Documents tab and tap the '
        '"Lock" button.\n'
        '2. Choose the files you want to hide. You can pick many at '
        'once.\n'
        '3. Aaral encrypts each file into the vault and checks the '
        'encrypted copy carefully. Only then is the original removed '
        'from your gallery / Files, so the file exists only inside '
        'Aaral. This works for documents too, not only photos.\n'
        '4. Aaral first explains, then Android may ask "Allow '
        'delete?" — tap Continue, then Allow. If you tap Keep '
        'originals, or your phone will not let Aaral delete a '
        'document, the original stays in your file manager and '
        'Aaral tells you plainly to delete it yourself (including '
        'Trash). (See the Folder access chapter to avoid this '
        'popup.)\n'
        '5. If locking fails for any reason, your original file is '
        'never touched.',
  ),
  GuideChapter(
    'Viewing & unlocking files',
    '1. Tap any file inside the vault to view or play it — photos, '
        'videos, music and PDFs all open inside Aaral. Screenshots '
        'are blocked while you view (Settings → Block screenshots, '
        'on by default; PIN and recovery key screens always stay '
        'blocked even if you turn it off).\n'
        '2. In the video player, tap the video to show the '
        'play/pause/seek controls. The ✕ button at the top-left is '
        'always visible; it and the phone\'s back button return you '
        'to the grid without locking the vault.\n'
        '3. To unlock a file back to your gallery: open it, tap the '
        '⋮ menu, and choose Unlock. It returns to the folder it came '
        'from (for example DCIM/Camera).\n'
        '4. Long-press files in the grid to select several at once, '
        'then unlock, move or delete them together.\n'
        '5. Export and Share make a normal (unencrypted) copy outside '
        'the vault — anyone with that copy can open it, so use them '
        'carefully.',
  ),
  GuideChapter(
    'Albums, folders & tabs',
    '1. Photos, Videos and Documents have separate tabs and never '
        'mix, so each kind is easy to find.\n'
        '2. When you lock a file, Aaral remembers its folder (Camera, '
        'WhatsApp, Download…) and puts it in a vault album of the '
        'same name automatically.\n'
        '3. In the Albums tab you can also create your own albums, '
        'rename them, and move files between albums (long-press to '
        'select, or use a file\'s ⋮ menu).\n'
        '4. Use the search box inside a tab to find a file by name.',
  ),
  GuideChapter(
    'Decoy vault',
    '1. The decoy vault is a second, separate vault opened by a '
        'different PIN — for situations where someone forces you to '
        'unlock the app. It looks and works like the real vault, so '
        'put a few harmless files in it.\n'
        '2. Set it up in Settings → Set up decoy vault (real vault '
        'only). The decoy PIN must be different from your real PIN.\n'
        '3. Inside the decoy vault, recovery, backup, decoy and '
        'fingerprint settings are hidden, so nothing reveals the '
        'real vault exists.\n'
        '4. Fingerprint always opens the real vault. If that is a '
        'risk for you, do not turn fingerprint unlock on.\n'
        '5. To remove the decoy: Settings → Decoy vault is on, and '
        'confirm with your real PIN. The decoy and its files are '
        'deleted permanently.',
  ),
  GuideChapter(
    'Recovery key (very important)',
    '1. Your recovery key is 24 English words. It can open your '
        'vault if you forget your PIN, and restore your backup on a '
        'new phone.\n'
        '2. Set it up in Settings → Recovery key. Write the words on '
        'paper, in order, and keep the paper somewhere safe — never '
        'as a photo or note inside the phone.\n'
        '3. Anyone who has these 24 words has your files. Treat the '
        'paper like the key to your house.\n'
        '4. Forgot your PIN? Tap "Forgot PIN?" on the unlock screen, '
        'enter the 24 words, then set a new PIN.\n'
        '5. If you lose BOTH the PIN and the recovery key, your '
        'files cannot be recovered — by anyone, including us. There '
        'is no reset.',
  ),
  GuideChapter(
    'Backup, Google Drive & Telegram sync',
    '1. Settings → Export encrypted backup saves a .aaralbak file. '
        'It is encrypted and can only be opened with your recovery '
        'key. Keep a copy somewhere safe (another phone, computer or '
        'cloud drive) and export a fresh one after locking important '
        'new files.\n'
        '2. To restore: on a fresh install tap "Restore from '
        'encrypted backup", or in Settings → Restore from backup. '
        'You need the 24 words and you will set a new PIN. The decoy '
        'vault is never included in a backup.\n'
        '3. Google Drive sync (optional): Settings → Connect Google '
        'Drive. Only the encrypted backup file syncs, into a hidden '
        'app folder in your own Drive. Google cannot read it — only '
        'your recovery key can open it.\n'
        '4. After connecting, backup uploads automatically after you '
        'lock, unlock or delete files. You can also tap Back up now, '
        'Restore from Drive, Delete cloud backup, or Disconnect in '
        'Settings.\n'
        '5. Telegram backup (optional): Settings → Connect Telegram. '
        'You can use Drive, Telegram, or both together — whichever '
        'you connect syncs automatically. First enter your own '
        'api_id and api_hash from my.telegram.org (API development '
        'tools), then log in with your phone number, the code '
        'Telegram sends, and your 2FA password if you have one. '
        'The same encrypted backup goes to a private "Aaral Backup" '
        'channel in your own Telegram account. The login screen '
        'says exactly where Telegram sent the code (the official '
        'Telegram chat in the Telegram app, SMS, or a call); if it '
        'does not arrive, Resend code counts down to when Telegram '
        'allows another code and then offers the next way, such as '
        'SMS, and "Wrong number? Start over" lets you correct the '
        'number without losing your saved api_id/api_hash. '
        'Telegram cannot read '
        'it — only your recovery key can open it. But be careful: '
        'if you lose the Telegram account or it is banned, this '
        'backup is lost with it, so keep the recovery key and, '
        'ideally, a second copy somewhere else. Back up now, '
        'Restore from Telegram, Delete cloud backup and Disconnect '
        'are in Settings, just like Drive.\n'
        '6. Which account is connected? Settings always shows it: '
        'for Telegram your profile photo, name, @username and '
        'phone number ("Connected as ..."), and for Google Drive '
        'the account email. Entering api_id/api_hash alone does '
        'not connect anything — if login is not finished, '
        'Settings says "Not connected — login not finished", '
        'shows which step is waiting (phone number, login code '
        'or 2FA password), and offers a Continue login button.\n'
        '7. Restore from Telegram, step by step: open Settings → '
        'Telegram backup and tap "Restore from Telegram" (it is '
        'always shown there, connected or not). If Telegram is '
        'not connected yet, first connect it — your own '
        'api_id/api_hash, phone number, login code, and 2FA '
        'password if you have one — logging in to the account '
        'that holds the backup. Then enter your 24-word recovery '
        'key and set a PIN for this phone. Aaral downloads the '
        'latest complete backup from your private "Aaral Backup" '
        'channel and restores it. Warning: restoring replaces '
        'the current vault — its PIN and every file locked in '
        'it — with the backup files, and this cannot be undone. '
        'If the backup or the recovery key is wrong, nothing '
        'changes. On a fresh install, tap "Restore from '
        'Telegram" on the setup screen and follow the same '
        'steps.',
  ),
  GuideChapter(
    'Folder access & auto-delete',
    'Normally Android asks "Allow delete?" every time you lock '
        'files. Two options remove that popup:\n'
        '1. Folder access (recommended): Settings → Folder access (no '
        'popup). Grant a folder such as DCIM or Pictures once, and '
        'locking files from that folder deletes the originals '
        'automatically. You can remove the grant any time in Settings. '
        'Android does not allow granting the Download folder this way, '
        'so files from Download still show the popup.\n'
        '2. Auto-delete originals (no popup): a switch in Settings. It '
        'needs Android\'s powerful "All files access" permission. '
        'Aaral only uses it to delete originals you lock, after the '
        'encrypted copy is verified. If All files access is granted '
        'but this switch is off, Aaral asks you first every time — '
        'it never uses the permission silently. Folder access is '
        'the gentler choice for most people.',
  ),
  GuideChapter(
    'Fingerprint & auto-lock',
    '1. Settings → Fingerprint unlock lets you open the real vault '
        'with your fingerprint instead of the PIN.\n'
        '2. If you add or remove a fingerprint in Android Settings, '
        'fingerprint unlock turns off for security — unlock with '
        'your PIN and turn it on again.\n'
        '3. Settings → Auto-lock controls how soon the vault locks '
        'after you leave the app: Immediately, 30 seconds, 1 minute '
        'or 5 minutes. "Immediately" is the safest.\n'
        '4. You can also lock right away any time: Settings → Lock '
        'now.',
  ),
  GuideChapter(
    'App disguise',
    '1. Settings → App disguise changes how Aaral appears on your '
        'home screen and in the app drawer: as Aaral, or disguised '
        'as Calculator, Notes or Weather with a plain icon.\n'
        '2. Before changing, Aaral warns you: your home-screen '
        'shortcut may disappear (add the new icon from the app '
        'drawer), and you must remember the new name to find the '
        'app.\n'
        '3. To change it back, open the app, unlock the real vault, '
        'and go to Settings → App disguise.\n'
        '4. Honest limit: only the launcher name and icon change. '
        'Android Settings → Apps still lists the app as Aaral.',
  ),
  GuideChapter(
    'Intruder selfie',
    '1. Settings → Intruder selfie (off by default). Turning it on '
        'asks for camera permission; without it, the switch stays '
        'off.\n'
        '2. From the 3rd wrong PIN in a row, every further wrong PIN '
        'takes one photo with the front camera, so you can see who '
        'tried to open your vault. The first two wrong PINs never '
        'photograph anyone.\n'
        '3. Photos are encrypted on this phone and can only be seen '
        'inside the real vault: Settings → Intruder attempts. '
        'Delete one photo or all of them there. After a successful '
        'unlock, Aaral tells you if new photos were saved.\n'
        '4. Honest limits: Android may show its camera indicator (a '
        'green dot) while a photo is taken, so this is discreet, not '
        'completely secret. In the dark, the photo may be too dark '
        'to recognise anyone.',
  ),
  GuideChapter(
    'Safety warnings — please read',
    '• Lose both your PIN and recovery key, and your files are '
        'gone forever. No one can reset them for you.\n'
        '• The recovery key is a master key: anyone with the 24 '
        'words can open your vault and backups. Keep it on paper, '
        'offline.\n'
        '• Aaral deletes originals from the gallery, but copies in '
        'Google Photos backup, the Trash/Recycle bin, or other apps '
        'are outside Aaral\'s control. Empty the Trash yourself and '
        'check Google Photos if that matters to you.\n'
        '• Exported or shared copies are normal unencrypted files. '
        'Once they leave Aaral, anyone can open them.\n'
        '• The decoy vault and app disguise protect against casual '
        'snooping and pressure, not against a forensic examination '
        'of the phone.\n'
        '• Keep an encrypted backup somewhere safe. If the phone is '
        'lost or broken, backup + recovery key are the only way '
        'back.',
  ),
];

const guideChaptersBn = <GuideChapter>[
  GuideChapter(
    'শুরু করা ও আপনার PIN',
    '১. প্রথমবার আড়াল খুললে ৬ সংখ্যার একটি PIN তৈরি করুন। '
        'নিশ্চিত করতে PIN-টি দুইবার দিন।\n'
        '২. এই PIN দিয়েই প্রতিবার ভল্ট খুলবে। এমন PIN বেছে নিন '
        'যা আপনি মনে রাখতে পারবেন, কিন্তু অন্য কেউ অনুমান করতে '
        'পারবে না — জন্মসাল বা 123456 নয়।\n'
        '৩. পরপর ৫ বার ভুল PIN দিলে আড়াল কিছুক্ষণ অপেক্ষা করতে '
        'বাধ্য করবে, এবং প্রতিবার অপেক্ষার সময় বাড়বে। এতে কেউ '
        'অনুমান করে PIN ভাঙতে পারবে না সহজে।\n'
        '৪. পরে PIN বদলাতে: Settings → Change PIN।\n'
        '৫. আপনার PIN কাউকে বলবেন না।',
  ),
  GuideChapter(
    'ফাইল লক করা (লুকানো)',
    '১. Photos, Videos বা Documents ট্যাব খুলে "Lock" বোতামে '
        'ট্যাপ করুন।\n'
        '২. যেসব ফাইল লুকাতে চান সেগুলো বেছে নিন। একসঙ্গে অনেক '
        'ফাইল বাছা যায়।\n'
        '৩. আড়াল প্রতিটি ফাইল এনক্রিপ্ট করে ভল্টে রাখে এবং '
        'এনক্রিপ্ট করা কপিটি ভালোভাবে যাচাই করে। তারপরই '
        'গ্যালারি / Files থেকে আসল ফাইলটি মুছে ফেলা হয়, যাতে '
        'ফাইলটি শুধু আড়ালের ভেতরেই থাকে। এটি ছবির মতো '
        'ডকুমেন্টের ক্ষেত্রেও কাজ করে।\n'
        '৪. আড়াল আগে বুঝিয়ে বলবে, তারপর Android "Allow '
        'delete?" জিজ্ঞেস করতে পারে — Continue, তারপর Allow '
        'চাপুন। Keep originals চাপলে, বা ফোন ডকুমেন্ট মুছতে না '
        'দিলে, আসল ফাইলটি file manager-এই থেকে যাবে এবং আড়াল '
        'স্পষ্ট করে বলবে নিজে মুছে ফেলতে (Trash-সহ)। (এই পপআপ '
        'এড়াতে Folder access অধ্যায়টি দেখুন।)\n'
        '৫. কোনো কারণে লক করা ব্যর্থ হলে আপনার আসল ফাইলে হাত '
        'দেওয়া হয় না।',
  ),
  GuideChapter(
    'ফাইল দেখা ও আনলক করা',
    '১. ভল্টের ভেতরে যেকোনো ফাইলে ট্যাপ করলেই তা দেখা বা '
        'চালানো যাবে — ছবি, ভিডিও, গান ও PDF সবই আড়ালের ভেতরে '
        'খোলে। দেখার সময় স্ক্রিনশট বন্ধ থাকে (Settings → Block '
        'screenshots, ডিফল্ট চালু; বন্ধ করলেও PIN ও recovery key '
        'স্ক্রিনে স্ক্রিনশট সবসময় বন্ধ থাকবে)।\n'
        '২. ভিডিও প্লেয়ারে ভিডিওতে ট্যাপ করলে play/pause/seek '
        'কন্ট্রোল ফিরে আসবে। উপরে বামদিকের ✕ বোতামটি সবসময় '
        'দেখা যায়; সেটি বা ফোনের back বোতাম চাপলে ভল্ট লক না '
        'হয়েই গ্রিডে ফিরে যাবেন।\n'
        '৩. ফাইল গ্যালারিতে ফেরত আনতে (আনলক): ফাইলটি খুলে ⋮ '
        'মেনু থেকে Unlock বেছে নিন। ফাইলটি যে ফোল্ডার থেকে '
        'এসেছিল (যেমন DCIM/Camera) সেখানেই ফিরে যাবে।\n'
        '৪. গ্রিডে ফাইলে লম্বা চাপ (long-press) দিলে একসঙ্গে '
        'অনেক ফাইল বেছে আনলক, সরানো বা মোছা যায়।\n'
        '৫. Export ও Share করলে ভল্টের বাইরে সাধারণ '
        '(এনক্রিপ্ট ছাড়া) কপি তৈরি হয় — সেই কপি যে পাবে সে-ই '
        'খুলতে পারবে, তাই সাবধানে ব্যবহার করুন।',
  ),
  GuideChapter(
    'অ্যালবাম, ফোল্ডার ও ট্যাব',
    '১. Photos, Videos ও Documents-এর আলাদা ট্যাব আছে, এরা '
        'কখনো মেশে না — তাই প্রতিটি ধরনের ফাইল সহজে পাওয়া '
        'যায়।\n'
        '২. ফাইল লক করলে আড়াল মনে রাখে ফাইলটি কোন ফোল্ডার '
        'থেকে এসেছে (Camera, WhatsApp, Download…) এবং একই নামের '
        'ভল্ট অ্যালবামে নিজে থেকেই রেখে দেয়।\n'
        '৩. Albums ট্যাবে নিজের অ্যালবামও তৈরি করা যায়, নাম '
        'বদলানো যায়, এবং ফাইল এক অ্যালবাম থেকে আরেক অ্যালবামে '
        'সরানো যায় (long-press করে বেছে নিন, অথবা ফাইলের ⋮ '
        'মেনু ব্যবহার করুন)।\n'
        '৪. ট্যাবের ভেতরের সার্চ বাক্সে নাম লিখে ফাইল খুঁজুন।',
  ),
  GuideChapter(
    'Decoy Vault (ভুয়া ভল্ট)',
    '১. Decoy vault হলো আলাদা PIN দিয়ে খোলা দ্বিতীয় একটি '
        'ভল্ট — কেউ জোর করে অ্যাপ খুলতে বাধ্য করলে তার জন্য। '
        'এটি আসল ভল্টের মতোই দেখতে ও কাজ করে, তাই এতে কিছু '
        'সাধারণ ফাইল রেখে দিন।\n'
        '২. চালু করতে: Settings → Set up decoy vault (শুধু আসল '
        'ভল্ট থেকে)। Decoy PIN আসল PIN থেকে আলাদা হতে হবে।\n'
        '৩. Decoy ভল্টের ভেতরে recovery, backup, decoy ও '
        'fingerprint সেটিং লুকানো থাকে, তাই আসল ভল্ট আছে বলে '
        'কিছুই বোঝা যায় না।\n'
        '৪. Fingerprint সবসময় আসল ভল্টই খোলে। এটি ঝুঁকি মনে '
        'হলে fingerprint unlock চালু করবেন না।\n'
        '৫. Decoy সরাতে: Settings → Decoy vault is on, তারপর '
        'আসল PIN দিয়ে নিশ্চিত করুন। Decoy ও তার ফাইল স্থায়ীভাবে '
        'মুছে যাবে।',
  ),
  GuideChapter(
    'Recovery Key (খুব গুরুত্বপূর্ণ)',
    '১. Recovery key হলো ২৪টি ইংরেজি শব্দ। PIN ভুলে গেলে এটি '
        'দিয়ে ভল্ট খোলা যায়, এবং নতুন ফোনে ব্যাকআপ ফেরত আনা '
        'যায়।\n'
        '২. চালু করতে: Settings → Recovery key। শব্দগুলো পরপর '
        'কাগজে লিখে নিরাপদ জায়গায় রাখুন — ফোনের ভেতরে ছবি বা '
        'নোট হিসেবে কখনোই নয়।\n'
        '৩. এই ২৪টি শব্দ যার হাতে যাবে, আপনার ফাইল তার হাতে '
        'যাবে। কাগজটিকে বাড়ির চাবির মতো যত্নে রাখুন।\n'
        '৪. PIN ভুলে গেছেন? আনলক স্ক্রিনে "Forgot PIN?" চাপুন, '
        '২৪টি শব্দ দিন, তারপর নতুন PIN ঠিক করুন।\n'
        '৫. PIN ও recovery key দুটোই হারালে আপনার ফাইল আর '
        'ফেরত পাওয়া যাবে না — আমাদের পক্ষেও না। কোনো reset '
        'নেই।',
  ),
  GuideChapter(
    'ব্যাকআপ, Google Drive ও Telegram sync',
    '১. Settings → Export encrypted backup দিলে একটি '
        '.aaralbak ফাইল তৈরি হয়। এটি এনক্রিপ্ট করা, শুধু '
        'recovery key দিয়েই খোলা যায়। কপিটি নিরাপদ জায়গায় '
        'রাখুন (অন্য ফোন, কম্পিউটার বা ক্লাউডে) এবং গুরুত্বপূর্ণ '
        'নতুন ফাইল লক করার পর নতুন ব্যাকআপ নিন।\n'
        '২. ফেরত আনতে: নতুন ইনস্টলে "Restore from encrypted '
        'backup" চাপুন, অথবা Settings → Restore from backup। ২৪টি '
        'শব্দ লাগবে এবং নতুন PIN ঠিক করতে হবে। Decoy vault '
        'ব্যাকআপে কখনোই থাকে না।\n'
        '৩. Google Drive sync (ঐচ্ছিক): Settings → Connect Google '
        'Drive। শুধু এনক্রিপ্ট করা ব্যাকআপ ফাইলটিই আপনার নিজের '
        'Drive-এর লুকানো অ্যাপ ফোল্ডারে sync হয়। Google এটি '
        'পড়তে পারে না — শুধু আপনার recovery key দিয়ে খোলা '
        'যায়।\n'
        '৪. Connect করার পর ফাইল লক, আনলক বা মুছলেই ব্যাকআপ '
        'নিজে থেকে আপলোড হয়। Settings থেকে Back up now, '
        'Restore from Drive, Delete cloud backup বা Disconnect-ও '
        'করা যায়।\n'
        '৫. Telegram ব্যাকআপ (ঐচ্ছিক): Settings → Connect Telegram। '
        'Drive, Telegram, অথবা দুটোই একসঙ্গে ব্যবহার করা যায় — '
        'যেটা connect করবেন সেটাতেই নিজে থেকে ব্যাকআপ যাবে। প্রথমে '
        'my.telegram.org (API development tools) থেকে নিজের api_id '
        'ও api_hash বসাতে হবে, তারপর ফোন নম্বর, Telegram-এর পাঠানো '
        'কোড, আর 2FA থাকলে পাসওয়ার্ড দিয়ে লগইন করতে হবে। কোড '
        'দেওয়ার স্ক্রিনে স্পষ্ট লেখা থাকবে কোড কোথায় পাঠানো হয়েছে '
        '(Telegram অ্যাপের অফিসিয়াল Telegram চ্যাটে, SMS-এ, নাকি '
        'কলে); কোড না এলে Resend code বোতামে countdown দেখাবে কতক্ষণ '
        'পর আবার পাঠানো যাবে, তারপর SMS-এর মতো পরের পদ্ধতিতে '
        'পাঠানো যাবে, আর নম্বর ভুল হলে "Wrong number? Start over" '
        'চেপে api_id/api_hash না হারিয়েই নম্বর ঠিক করা যাবে। একই '
        'এনক্রিপ্ট করা ব্যাকআপ আপনার নিজের Telegram অ্যাকাউন্টের '
        'private "Aaral Backup" channel-এ যাবে। Telegram এটি পড়তে '
        'পারে না — শুধু recovery key দিয়ে খোলা যায়। তবে সাবধান: '
        'Telegram অ্যাকাউন্ট হারালে বা ব্যান হলে এই ব্যাকআপও হারিয়ে '
        'যাবে, তাই recovery key যত্নে রাখুন এবং সম্ভব হলে আরেকটি '
        'কপি অন্য জায়গায়ও রাখুন। Back up now, Restore from '
        'Telegram, Delete cloud backup ও Disconnect Settings-এই '
        'আছে, Drive-এর মতোই।\n'
        '৬. কোন অ্যাকাউন্ট connect আছে? Settings-এ সবসময় দেখা '
        'যাবে: Telegram-এর ক্ষেত্রে আপনার প্রোফাইল ছবি, নাম, '
        '@username ও ফোন নম্বর ("Connected as ..."), আর Google '
        'Drive-এর ক্ষেত্রে অ্যাকাউন্টের ইমেইল। শুধু api_id/api_hash '
        'বসালেই connect হয় না — লগইন শেষ না হলে Settings-এ '
        '"Not connected — login not finished" লেখা থাকবে, কোন '
        'ধাপ বাকি (ফোন নম্বর, লগইন কোড নাকি 2FA পাসওয়ার্ড) '
        'তা দেখাবে, আর Continue login বোতাম থাকবে।\n'
        '৭. Telegram থেকে restore, ধাপে ধাপে: Settings → Telegram '
        'backup খুলে "Restore from Telegram" চাপুন (connect থাকুক '
        'বা না থাকুক, বোতামটি সবসময় সেখানে দেখা যাবে)। Telegram '
        'connect করা না থাকলে আগে connect করুন — নিজের '
        'api_id/api_hash, ফোন নম্বর, লগইন কোড, আর 2FA থাকলে '
        'পাসওয়ার্ড দিয়ে, যে অ্যাকাউন্টে ব্যাকআপ আছে সেটিতে '
        'লগইন করুন। তারপর ২৪ শব্দের recovery key দিন এবং এই '
        'ফোনের জন্য PIN ঠিক করুন। আড়াল আপনার private "Aaral '
        'Backup" channel থেকে সর্বশেষ সম্পূর্ণ ব্যাকআপ নামিয়ে '
        'restore করবে। সতর্কবার্তা: restore করলে বর্তমান ভল্ট — '
        'তার PIN ও ভেতরে লক করা সব ফাইল — ব্যাকআপের ফাইল দিয়ে '
        'বদলে যাবে, এবং এটি ফেরানো যাবে না। ব্যাকআপ বা recovery '
        'key ভুল হলে কিছুই বদলাবে না। নতুন ইনস্টলে setup '
        'স্ক্রিনে "Restore from Telegram" চেপে একই ধাপ অনুসরণ '
        'করুন।',
  ),
  GuideChapter(
    'Folder access ও Auto-delete',
    'সাধারণত ফাইল লক করার সময় Android প্রতিবার "Allow '
        'delete?" জিজ্ঞেস করে। দুটি উপায়ে এই পপআপ বন্ধ করা যায়:\n'
        '১. Folder access (সুপারিশ করা হয়): Settings → Folder '
        'access (no popup)। DCIM বা Pictures-এর মতো ফোল্ডারে '
        'একবার অনুমতি দিলে, সেই ফোল্ডার থেকে লক করা ফাইলের আসল '
        'কপি নিজে থেকেই মুছে যাবে। অনুমতি যেকোনো সময় Settings '
        'থেকে সরানো যায়। Android Download ফোল্ডারে এভাবে অনুমতি '
        'দিতে দেয় না, তাই Download থেকে লক করলে পপআপ আসবেই।\n'
        '২. Auto-delete originals (no popup): Settings-এর একটি '
        'সুইচ। এর জন্য Android-এর শক্তিশালী "All files access" '
        'অনুমতি লাগে। আড়াল এটি শুধু আপনার লক করা ফাইলের আসল '
        'কপি মোছার কাজেই ব্যবহার করে, এনক্রিপ্ট করা কপি যাচাই '
        'হওয়ার পর। All files access দেওয়া থাকলেও সুইচ বন্ধ '
        'থাকলে আড়াল প্রতিবার আগে আপনার কাছে জানতে চাইবে — '
        'চুপচাপ এই অনুমতি ব্যবহার করবে না। বেশিরভাগ মানুষের '
        'জন্য Folder access-ই নরম ও ভালো পছন্দ।',
  ),
  GuideChapter(
    'Fingerprint ও Auto-lock',
    '১. Settings → Fingerprint unlock চালু করলে PIN-এর বদলে '
        'আঙুলের ছাপ দিয়েই আসল ভল্ট খোলা যাবে।\n'
        '২. Android Settings-এ আঙুলের ছাপ যোগ বা বাদ দিলে '
        'নিরাপত্তার জন্য fingerprint unlock বন্ধ হয়ে যাবে — '
        'PIN দিয়ে খুলে আবার চালু করুন।\n'
        '৩. Settings → Auto-lock ঠিক করে অ্যাপ ছেড়ে গেলে কত '
        'তাড়াতাড়ি ভল্ট লক হবে: Immediately, 30 seconds, '
        '1 minute বা 5 minutes। "Immediately"-ই সবচেয়ে নিরাপদ।\n'
        '৪. যেকোনো সময় সঙ্গে সঙ্গে লকও করা যায়: Settings → '
        'Lock now।',
  ),
  GuideChapter(
    'App Disguise (ছদ্মবেশ)',
    '১. Settings → App disguise দিয়ে হোম স্ক্রিন ও অ্যাপ '
        'ড্রয়ারে আড়াল কীভাবে দেখাবে তা বদলানো যায়: Aaral '
        'হিসেবে, অথবা Calculator, Notes বা Weather-এর ছদ্মবেশে '
        'সাধারণ আইকনসহ।\n'
        '২. বদলানোর আগে আড়াল সতর্ক করবে: হোম স্ক্রিনের '
        'শর্টকাট হারিয়ে যেতে পারে (অ্যাপ ড্রয়ার থেকে নতুন '
        'আইকন আবার যোগ করুন), এবং অ্যাপটি খুঁজে পেতে নতুন '
        'নামটি মনে রাখতে হবে।\n'
        '৩. ফিরিয়ে আনতে অ্যাপ খুলে আসল ভল্ট আনলক করে '
        'Settings → App disguise-এ যান।\n'
        '৪. সৎ সীমাবদ্ধতা: শুধু লঞ্চারের নাম ও আইকন বদলায়। '
        'Android Settings → Apps-এ অ্যাপটি Aaral নামেই থাকবে।',
  ),
  GuideChapter(
    'Intruder Selfie',
    '১. Settings → Intruder selfie (ডিফল্ট বন্ধ)। চালু করতে '
        'গেলে ক্যামেরার অনুমতি চাইবে; অনুমতি না দিলে সুইচ বন্ধই '
        'থাকবে।\n'
        '২. পরপর ৩য় ভুল PIN থেকে, এরপর প্রতিটি ভুল PIN-এ '
        'সামনের ক্যামেরায় একটি করে ছবি তোলা হবে, যাতে কে '
        'ভল্ট খুলতে চেয়েছিল তা দেখতে পারেন। প্রথম দুটি ভুল '
        'PIN-এ কারো ছবি তোলা হয় না।\n'
        '৩. ছবিগুলো এই ফোনেই এনক্রিপ্ট করে রাখা হয় এবং শুধু '
        'আসল ভল্টের ভেতরেই দেখা যায়: Settings → Intruder '
        'attempts। সেখান থেকে একটি বা সব ছবি মোছা যায়। সফলভাবে '
        'আনলকের পর নতুন ছবি থাকলে আড়াল জানিয়ে দেবে।\n'
        '৪. সৎ সীমাবদ্ধতা: ছবি তোলার সময় Android তার ক্যামেরা '
        'ইন্ডিকেটর (সবুজ ডট) দেখাতে পারে, তাই এটি গোপনীয় হলেও '
        'সম্পূর্ণ অদৃশ্য নয়। অন্ধকারে ছবি এত অন্ধকার হতে পারে '
        'যে কাউকে চেনা যাবে না।',
  ),
  GuideChapter(
    'নিরাপত্তা সতর্কতা — অবশ্যই পড়ুন',
    '• PIN ও recovery key দুটোই হারালে ফাইল চিরদিনের জন্য '
        'হারিয়ে যাবে। কেউ reset করে দিতে পারবে না।\n'
        '• Recovery key হলো মাস্টার চাবি: ২৪টি শব্দ যার কাছে, '
        'ভল্ট ও ব্যাকআপ তার কাছে। কাগজে লিখে অফলাইনে রাখুন।\n'
        '• আড়াল গ্যালারি থেকে আসল ফাইল মুছে দেয়, কিন্তু Google '
        'Photos ব্যাকআপ, Trash/Recycle bin বা অন্য অ্যাপে থাকা '
        'কপি আড়ালের নিয়ন্ত্রণের বাইরে। নিজে Trash খালি করুন '
        'এবং দরকার হলে Google Photos দেখে নিন।\n'
        '• Export বা Share করা কপি সাধারণ এনক্রিপ্ট-ছাড়া ফাইল। '
        'আড়ালের বাইরে গেলে যে কেউ খুলতে পারবে।\n'
        '• Decoy vault ও app disguise সাধারণ কৌতূহল ও চাপ থেকে '
        'বাঁচায়, ফোনের ফরেনসিক পরীক্ষা থেকে নয়।\n'
        '• এনক্রিপ্ট করা ব্যাকআপ নিরাপদ জায়গায় রাখুন। ফোন '
        'হারালে বা নষ্ট হলে ব্যাকআপ + recovery key-ই ফেরার '
        'একমাত্র উপায়।',
  ),
];

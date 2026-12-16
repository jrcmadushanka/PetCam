# Privacy and permissions

Pet Cam works entirely on your device. It has no accounts, no analytics, no advertising and no
server. It never uploads photos, videos or audio.

## Permissions

| Permission | When it's requested | Why | If you deny it |
|---|---|---|---|
| Camera | On first launch | To show the viewfinder and take photos and videos | Pet Cam explains why and asks again; if Android won't show the prompt any more, it links to system settings |
| Microphone | When you first record video with "Record microphone audio" on | To include sound in videos | Videos are recorded without sound; photos are unaffected |
| Storage (Android 9 and older only) | Before the first save | Older Android versions need it to save to shared folders | Capture can't save on those versions |

Pet Cam doesn't request broad photo or video read permissions. On Android 10 and later it only
sees the media it saved itself, plus anything you add with "Add from your photos".

## Adding photos and videos you already have

"Add from your photos" in the gallery opens Android's system photo picker. Pet Cam gets read
access only to the items you pick, never to the rest of your library. To keep showing them after
a restart, Pet Cam asks Android to remember that access and stores a list of their references on
the device. It doesn't copy the files.

Removing an added item in Pet Cam gives that access back and drops the reference. The original
stays in your phone's photos.

## Where media is stored

Photos go to `Pictures/PetCam` and videos to `Movies/PetCam` through Android's MediaStore, so
other gallery apps can see them like any other photo or video. Deleting one of these in Pet Cam
removes the file from the device.

## Sharing

Sharing only happens when you tap Share, or when you turn on "Auto-open share after save".
Either way, the Android Sharesheet or the app you pick handles what happens next; Pet Cam
never posts anything itself. The receiving app gets temporary read access to that one file.

To offer TikTok, CapCut, Instagram or WhatsApp shortcuts, Pet Cam asks Android which installed
apps can receive a shared image or video. It doesn't scan or list your other apps.

## Play Console Data safety (draft)

- Data collected: none.
- Data shared: none. User-initiated shares go through the system Sharesheet to the app the
  user picks.
- Data stays on device; there's no transmission, so no encryption in transit applies.

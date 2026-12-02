import 'package:pigeon/pigeon.dart';

class LensOption {
  LensOption({
    required this.id,
    required this.label,
    required this.role,
    required this.facing,
    required this.zoomRatio,
    required this.focalLength35mm,
    required this.openable,
    required this.exposed,
    required this.logical,
    required this.stopRatio,
    required this.physicalCameraId,
  });

  String id;
  String label;
  String role;
  String facing;
  double zoomRatio;
  double focalLength35mm;
  bool openable;
  bool exposed;
  bool logical;
  double stopRatio;
  String physicalCameraId;
}

class RecordingMode {
  RecordingMode({
    required this.id,
    required this.label,
    required this.resolution,
    required this.aspect,
    required this.width,
    required this.height,
    required this.fps,
    required this.fpsLabel,
    required this.ntsc,
    required this.bitrate,
    required this.bitDepth,
    required this.codec,
    required this.transfer,
    required this.colorSpace,
    required this.enabled,
    required this.reason,
  });

  String id;
  String label;
  String resolution;
  String aspect;
  int width;
  int height;
  int fps;
  String fpsLabel;
  bool ntsc;
  int bitrate;
  int bitDepth;
  String codec;
  String transfer;
  String colorSpace;
  bool enabled;
  String reason;
}

class ShootProfile {
  ShootProfile({required this.id, required this.name, required this.lensCount});

  String id;
  String name;
  int lensCount;
}

class LensSetLens {
  LensSetLens({
    required this.id,
    required this.label,
    required this.facing,
    required this.role,
    required this.selected,
  });

  String id;
  String label;
  String facing;
  String role;
  bool selected;
}

class ProfileSettings {
  ProfileSettings({
    required this.blackLevel,
    required this.gamma,
    required this.blackGammaRange,
    required this.blackGammaLevel,
    required this.kneeMode,
    required this.kneeAutoMaxPoint,
    required this.kneeAutoSensitivity,
    required this.kneePoint,
    required this.kneeSlope,
    required this.colorMode,
    required this.saturation,
    required this.colorPhase,
    required this.colorDepthR,
    required this.colorDepthG,
    required this.colorDepthB,
    required this.colorDepthC,
    required this.colorDepthM,
    required this.colorDepthY,
  });

  int blackLevel;
  String gamma;
  String blackGammaRange;
  int blackGammaLevel;
  String kneeMode;
  int kneeAutoMaxPoint;
  String kneeAutoSensitivity;
  int kneePoint;
  int kneeSlope;
  String colorMode;
  int saturation;
  int colorPhase;
  int colorDepthR;
  int colorDepthG;
  int colorDepthB;
  int colorDepthC;
  int colorDepthM;
  int colorDepthY;
}

class PictureProfileInfo {
  PictureProfileInfo({
    required this.id,
    required this.name,
    required this.builtIn,
  });

  String id;
  String name;
  bool builtIn;
}

class MediaClip {
  MediaClip({
    required this.id,
    required this.volume,
    required this.name,
    required this.uri,
    required this.durationMs,
    required this.sizeBytes,
    required this.width,
    required this.height,
    required this.dateAddedMs,
  });

  String id;
  String volume;
  String name;
  String uri;
  int durationMs;
  int sizeBytes;
  int width;
  int height;
  int dateAddedMs;
}

class MediaStorageInfo {
  MediaStorageInfo({required this.freeBytes, required this.totalBytes});

  int freeBytes;
  int totalBytes;
}

class StorageDestination {
  StorageDestination({
    required this.id,
    required this.label,
    required this.freeBytes,
    required this.totalBytes,
    required this.removable,
  });

  String id;
  String label;
  int freeBytes;
  int totalBytes;
  bool removable;
}

class AudioInputOption {
  AudioInputOption({
    required this.key,
    required this.name,
    required this.type,
    required this.detail,
  });

  String key;
  String name;
  String type;
  String detail;
}

class AudioTelemetry {
  AudioTelemetry({
    required this.peakDbL,
    required this.peakDbR,
    required this.rmsDbL,
    required this.rmsDbR,
    required this.clipped,
    required this.active,
  });

  double peakDbL;
  double peakDbR;
  double rmsDbL;
  double rmsDbR;
  bool clipped;
  bool active;
}

class CameraState {
  CameraState({
    required this.isOpen,
    required this.error,
    required this.cameraId,
    this.activePhysicalCameraId,
    required this.cameraIds,
    required this.cameraLabels,
    required this.iso,
    required this.isoMin,
    required this.isoMax,
    required this.shutterNs,
    required this.shutterMinNs,
    required this.shutterMaxNs,
    required this.focusDiopters,
    required this.focusMin,
    required this.focusMax,
    required this.focusShiftSpeed,
    required this.whiteBalanceMode,
    required this.whiteBalanceModes,
    required this.whiteBalanceKelvin,
    required this.whiteBalanceTint,
    required this.manualWhiteBalanceSupported,
    required this.autoExposure,
    required this.autoFocus,
    required this.autoFocusSupported,
    required this.focusMode,
    required this.focusModes,
    required this.focusLocked,
    required this.focusLockAvailable,
    required this.focusAreaMode,
    required this.focusAreaModes,
    required this.focusAreaAvailable,
    required this.focusAreaReason,
    required this.afState,
    this.focusPullA,
    this.focusPullB,
    required this.focusPullRunning,
    required this.focusPullProgress,
    required this.aeLocked,
    required this.aeLockAvailable,
    required this.previewWidth,
    required this.previewHeight,
    required this.previewOutputWidth,
    required this.previewOutputHeight,
    required this.previewQuality,
    required this.previewRotationDegrees,
    required this.recordingOrientationHint,
    required this.previewQuarterTurns,
    required this.zoomRatio,
    required this.zoomMin,
    required this.zoomMax,
    required this.lenses,
    required this.recordingMode,
    required this.recordingModes,
    required this.storageDestination,
    required this.storageDestinations,
    required this.bitrateMode,
    required this.bitrateTarget,
    required this.bitratePresets,
    required this.lensSetMode,
    required this.lensSetLenses,
    required this.shootProfiles,
    required this.activeShootProfile,
    required this.tenBit,
    required this.hlgAvailable,
    required this.hlgReason,
    required this.tenBitRecommendedProfile,
    required this.timelapseIntervalMs,
    required this.isRecording,
    required this.isRecordingPaused,
    required this.recordingSeconds,
    required this.clipPath,
    required this.recordingError,
    required this.shutterAngle,
    required this.frameRate,
    required this.gyroSampleCount,
    required this.profile,
    required this.pictureProfiles,
    required this.profileSettings,
    required this.creativeLut,
    required this.monitorLut,
    required this.luts,
    required this.lutImporting,
    this.lutError,
    required this.zebra,
    required this.zebraThreshold,
    required this.levelSupported,
    required this.levelVisible,
    required this.falseColor,
    required this.peaking,
    required this.peakingSensitivity,
    required this.peakingStrength,
    required this.edgeMode,
    required this.edgeModes,
    required this.noiseReduction,
    required this.noiseReductionModes,
    required this.hotPixelMode,
    required this.hotPixelModes,
    required this.aberrationMode,
    required this.aberrationModes,
    required this.distortionMode,
    required this.distortionModes,
    required this.antibanding,
    required this.antibandingModes,
    required this.shadingCorrection,
    required this.shadingSupported,
    required this.oisSupported,
    required this.oisEnabled,
    required this.eisSupported,
    required this.eisEnabled,
    required this.torchAvailable,
    required this.torchEnabled,
    required this.torchMode,
    required this.stabilizationMode,
    required this.stabilizationModes,
    required this.exposureMode,
    required this.exposureModes,
    required this.deviceKey,
    required this.deviceQuirks,
    required this.deviceCalibrationActive,
    required this.deviceCalibrationSource,
    required this.deviceDatabaseVersion,
    required this.deviceReportOptIn,
    required this.deviceReportRunning,
    required this.deviceReportReady,
    this.deviceReportAtMs,
    required this.deviceReportPromptDismissed,
    required this.deviceReportPath,
    required this.deviceReportError,
    required this.audioInputs,
    required this.audioInputKey,
    required this.audioGainDb,
    required this.audioLimiter,
    required this.audioPermissionGranted,
    required this.audioAvailable,
    required this.audioError,
    required this.audioSource,
    required this.audioSampleRate,
    required this.audioChannels,
    required this.histogram,
    required this.waveform,
    required this.waveformColumns,
    required this.waveformBins,
  });

  bool isOpen;
  String? error;
  String cameraId;
  String? activePhysicalCameraId;
  List<String> cameraIds;
  List<String> cameraLabels;
  int iso;
  int isoMin;
  int isoMax;
  int shutterNs;
  int shutterMinNs;
  int shutterMaxNs;
  double focusDiopters;
  double focusMin;
  double focusMax;
  double focusShiftSpeed;
  String whiteBalanceMode;
  List<String> whiteBalanceModes;
  int whiteBalanceKelvin;
  int whiteBalanceTint;
  bool manualWhiteBalanceSupported;
  bool autoExposure;
  bool autoFocus;
  bool autoFocusSupported;
  String focusMode;
  List<String> focusModes;
  bool focusLocked;
  bool focusLockAvailable;
  String focusAreaMode;
  List<String> focusAreaModes;
  bool focusAreaAvailable;
  String focusAreaReason;
  String afState;
  double? focusPullA;
  double? focusPullB;
  bool focusPullRunning;
  double focusPullProgress;
  bool aeLocked;
  bool aeLockAvailable;
  int previewWidth;
  int previewHeight;
  int previewOutputWidth;
  int previewOutputHeight;
  String previewQuality;
  int previewRotationDegrees;
  int recordingOrientationHint;
  int previewQuarterTurns;
  double zoomRatio;
  double zoomMin;
  double zoomMax;
  List<LensOption> lenses;
  String recordingMode;
  List<RecordingMode> recordingModes;
  String storageDestination;
  List<StorageDestination> storageDestinations;
  String bitrateMode;
  int bitrateTarget;
  List<int> bitratePresets;
  String lensSetMode;
  List<LensSetLens> lensSetLenses;
  List<ShootProfile> shootProfiles;
  String activeShootProfile;
  bool tenBit;
  bool hlgAvailable;
  String hlgReason;
  String tenBitRecommendedProfile;
  int timelapseIntervalMs;
  bool isRecording;
  bool isRecordingPaused;
  int recordingSeconds;
  String? clipPath;
  String? recordingError;
  double shutterAngle;
  int frameRate;
  int gyroSampleCount;
  String profile;
  List<PictureProfileInfo> pictureProfiles;
  ProfileSettings profileSettings;
  String creativeLut;
  String monitorLut;
  List<String> luts;
  bool lutImporting;
  String? lutError;
  bool zebra;
  double zebraThreshold;
  bool levelSupported;
  bool levelVisible;
  bool falseColor;
  bool peaking;
  double peakingSensitivity;
  double peakingStrength;
  String edgeMode;
  List<String> edgeModes;
  String noiseReduction;
  List<String> noiseReductionModes;
  String hotPixelMode;
  List<String> hotPixelModes;
  String aberrationMode;
  List<String> aberrationModes;
  String distortionMode;
  List<String> distortionModes;
  String antibanding;
  List<String> antibandingModes;
  bool shadingCorrection;
  bool shadingSupported;
  bool oisSupported;
  bool oisEnabled;
  bool eisSupported;
  bool eisEnabled;
  bool torchAvailable;
  bool torchEnabled;
  String torchMode;
  String stabilizationMode;
  List<String> stabilizationModes;
  String exposureMode;
  List<String> exposureModes;
  String deviceKey;
  List<String> deviceQuirks;
  bool deviceCalibrationActive;
  String? deviceCalibrationSource;
  int deviceDatabaseVersion;
  bool deviceReportOptIn;
  bool deviceReportRunning;

  bool deviceReportReady;

  int? deviceReportAtMs;

  bool deviceReportPromptDismissed;
  String? deviceReportPath;
  String? deviceReportError;
  List<AudioInputOption> audioInputs;
  String audioInputKey;
  double audioGainDb;
  bool audioLimiter;
  bool audioPermissionGranted;
  bool audioAvailable;
  String? audioError;
  String? audioSource;
  int audioSampleRate;
  int audioChannels;
  Uint8List histogram;
  Uint8List waveform;
  int waveformColumns;
  int waveformBins;
}

class LevelTelemetry {
  LevelTelemetry({
    required this.available,
    required this.rollDegrees,
    required this.pitchDegrees,
  });

  bool available;
  double rollDegrees;
  double pitchDegrees;
}

class CameraTelemetry {
  CameraTelemetry({
    required this.iso,
    required this.shutterNs,
    required this.shutterAngle,
    required this.focusDiopters,
    required this.whiteBalanceMode,
    required this.whiteBalanceKelvin,
    required this.whiteBalanceTint,
    required this.zoomRatio,
    required this.isRecording,
    required this.isRecordingPaused,
    required this.recordingSeconds,
    this.clipPath,
    this.recordingError,
    required this.focusPullRunning,
    required this.focusPullProgress,
    required this.frameRate,
    required this.gyroSampleCount,
    required this.exposureMode,
    required this.zebra,
    required this.falseColor,
    required this.peaking,
    required this.peakingSensitivity,
    required this.peakingStrength,
    required this.tenBit,
    required this.hlgAvailable,
    required this.hlgReason,
    this.activePhysicalCameraId,
    required this.histogram,
    required this.waveform,
    required this.waveformColumns,
    required this.waveformBins,
  });

  int iso;
  int shutterNs;
  double shutterAngle;
  double focusDiopters;
  String whiteBalanceMode;
  int whiteBalanceKelvin;
  int whiteBalanceTint;
  double zoomRatio;
  bool isRecording;
  bool isRecordingPaused;
  int recordingSeconds;
  String? clipPath;
  String? recordingError;
  bool focusPullRunning;
  double focusPullProgress;
  int frameRate;
  int gyroSampleCount;
  String exposureMode;
  bool zebra;
  bool falseColor;
  bool peaking;
  double peakingSensitivity;
  double peakingStrength;
  bool tenBit;
  bool hlgAvailable;
  String hlgReason;
  String? activePhysicalCameraId;
  Uint8List histogram;
  Uint8List waveform;
  int waveformColumns;
  int waveformBins;
}

@HostApi()
abstract class SlateCamHostApi {
  int openCamera();

  bool cameraPermissionGranted();

  void requestCameraPermissions();

  void closeCamera();

  void setIso(int iso);

  void setShutterNs(int nanoseconds);

  void setShutterAngle(double degrees);

  void setFocusDiopters(double diopters);

  void setWhiteBalanceMode(String mode);

  void setManualWhiteBalance(int kelvin, int tint);

  void setExposureMode(String mode);

  void setTorchMode(String mode);

  void setAnalysisOverlayVisible(bool visible);

  void setLevelOverlayVisible(bool visible);

  void setCameraId(String id);

  void selectLens(String id);

  void selectLensStop(String id, double ratio);

  void setZoom(double ratio);

  void setFocusPoint(double x, double y);

  void setFocusAreaMode(String mode);

  void setPreviewQuality(String quality);

  void toggleOrientation();

  void selectRecordingMode(String id);

  void setRecordingBitrate(String mode, int targetBps);

  void setStorageDestination(String id);

  void setTimelapseInterval(int intervalMs);

  void setLensSetMode(String mode);

  void setLensInSet(String id, bool selected);

  void saveShootProfile(String name);

  void applyShootProfile(String id);

  void renameShootProfile(String id, String name);

  void deleteShootProfile(String id);

  void setFocusMode(String mode);

  void setFocusLock(bool locked);

  void setFocusPullPoint(String point);

  void startFocusPull(int durationMs);

  void cancelFocusPull();

  void setAeLock(bool locked);

  void startRecording();

  void pauseRecording();

  void resumeRecording();

  void stopRecording();

  void setProfile(String profileId);

  void setProfileSettings(ProfileSettings settings);

  void resetProfile();

  void resetProfileParameter(String key);

  String createPictureProfile(String name);

  void renamePictureProfile(String id, String name);

  void deletePictureProfile(String id);

  void setCreativeLut(String lutId);

  void setMonitorLut(String lutId);

  void setZebra(bool enabled);

  void importLut();

  void setZebraThreshold(double threshold);

  void setFalseColor(bool enabled);

  void setPeaking(bool enabled, double sensitivity, double strength);

  void setEdgeMode(String mode);

  void setNoiseReduction(String mode);

  void setHotPixelMode(String mode);

  void setAberrationMode(String mode);

  void setDistortionMode(String mode);

  void setAntibanding(String mode);

  void setShadingCorrection(bool enabled);

  void setStabilizationMode(String mode);

  void setDeviceReportOptIn(bool enabled);

  void runDeviceReport();

  void dismissDeviceReportPrompt();

  bool shareDeviceReport();

  void reloadDeviceDatabase();

  void reloadLuts();

  bool isProbeMode();

  String appVersion();

  @TaskQueue(type: TaskQueueType.serialBackgroundThread)
  List<MediaClip> listMediaClips();

  @TaskQueue(type: TaskQueueType.serialBackgroundThread)
  MediaStorageInfo mediaStorageInfo();

  @TaskQueue(type: TaskQueueType.serialBackgroundThread)
  String? mediaClipThumbnail(String id);

  @TaskQueue(type: TaskQueueType.serialBackgroundThread)
  double mediaClipFrameRate(String id);

  @TaskQueue(type: TaskQueueType.serialBackgroundThread)
  bool deleteMediaClip(String id);

  @TaskQueue(type: TaskQueueType.serialBackgroundThread)
  String? renameMediaClip(String id, String name);

  bool shareMediaClip(String id);

  List<AudioInputOption> listAudioInputs();

  void setAudioInput(String key);

  void setAudioGain(double db);

  void setAudioLimiter(bool enabled);

  void refreshAudioInputs();
}

@FlutterApi()
abstract class SlateCamFlutterApi {
  void onState(CameraState state);

  void onTelemetry(CameraTelemetry telemetry);

  void onAudio(AudioTelemetry audio);

  void onLevel(LevelTelemetry level);
}

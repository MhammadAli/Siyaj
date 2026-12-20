/// Status and lightweight telemetry for the native AI Screen Guard pipeline.
class ScreenGuardStatus {
  final bool isRunning;
  final bool isPausedScreenOff;
  final bool isStrictMode;
  final bool modelsReady;
  final bool modelLoaded;
  final String captureMode;
  final int pollingIntervalMs;
  final int framesCaptured;
  final int framesSkippedDiff;
  final int framesSkippedSecure;
  final int framesEvaluated;
  final int blocksTriggered;
  final int lastInferenceMs;
  final double lastMaxScore;
  final String lastTopLabel;
  final String lastForegroundApp;
  final bool lastScreenSecure;
  final String lastStopReason;
  final bool wasInterrupted;
  final int? disableUnlockAtMillis;
  final String oemManufacturer;

  const ScreenGuardStatus({
    required this.isRunning,
    required this.isPausedScreenOff,
    required this.isStrictMode,
    required this.modelsReady,
    required this.modelLoaded,
    required this.captureMode,
    required this.pollingIntervalMs,
    required this.framesCaptured,
    required this.framesSkippedDiff,
    this.framesSkippedSecure = 0,
    required this.framesEvaluated,
    required this.blocksTriggered,
    required this.lastInferenceMs,
    required this.lastMaxScore,
    required this.lastTopLabel,
    required this.lastForegroundApp,
    this.lastScreenSecure = false,
    this.lastStopReason = '',
    this.wasInterrupted = false,
    this.disableUnlockAtMillis,
    required this.oemManufacturer,
  });

  const ScreenGuardStatus.initial()
    : isRunning = false,
      isPausedScreenOff = false,
      isStrictMode = false,
      modelsReady = false,
      modelLoaded = false,
      captureMode = '',
      pollingIntervalMs = 5000,
      framesCaptured = 0,
      framesSkippedDiff = 0,
      framesSkippedSecure = 0,
      framesEvaluated = 0,
      blocksTriggered = 0,
      lastInferenceMs = 0,
      lastMaxScore = 0.0,
      lastTopLabel = '',
      lastForegroundApp = '',
      lastScreenSecure = false,
      lastStopReason = '',
      wasInterrupted = false,
      disableUnlockAtMillis = null,
      oemManufacturer = 'Android';

  bool get isPendingDisable =>
      disableUnlockAtMillis != null && disableUnlockAtMillis! > 0;

  factory ScreenGuardStatus.fromMap(Map<Object?, Object?> map) {
    final rawUnlock = (map['disableUnlockAtMillis'] as num?)?.toInt();
    return ScreenGuardStatus(
      isRunning: map['isRunning'] as bool? ?? false,
      isPausedScreenOff: map['isPausedScreenOff'] as bool? ?? false,
      isStrictMode: map['isStrictMode'] as bool? ?? false,
      modelsReady: map['modelsReady'] as bool? ?? false,
      modelLoaded: map['modelLoaded'] as bool? ?? false,
      captureMode: map['captureMode'] as String? ?? '',
      pollingIntervalMs: (map['pollingIntervalMs'] as num?)?.toInt() ?? 5000,
      framesCaptured: (map['framesCaptured'] as num?)?.toInt() ?? 0,
      framesSkippedDiff: (map['framesSkippedDiff'] as num?)?.toInt() ?? 0,
      framesSkippedSecure: (map['framesSkippedSecure'] as num?)?.toInt() ?? 0,
      framesEvaluated: (map['framesEvaluated'] as num?)?.toInt() ?? 0,
      blocksTriggered: (map['blocksTriggered'] as num?)?.toInt() ?? 0,
      lastInferenceMs: (map['lastInferenceMs'] as num?)?.toInt() ?? 0,
      lastMaxScore: (map['lastMaxScore'] as num?)?.toDouble() ?? 0.0,
      lastTopLabel: map['lastTopLabel'] as String? ?? '',
      lastForegroundApp: map['lastForegroundApp'] as String? ?? '',
      lastScreenSecure: map['lastScreenSecure'] as bool? ?? false,
      lastStopReason: map['lastStopReason'] as String? ?? '',
      wasInterrupted: map['wasInterrupted'] as bool? ?? false,
      disableUnlockAtMillis:
          (rawUnlock != null && rawUnlock > 0) ? rawUnlock : null,
      oemManufacturer: map['oemManufacturer'] as String? ?? 'Android',
    );
  }

  String get formattedCadence {
    final seconds = pollingIntervalMs / 1000.0;
    final text = seconds.toStringAsFixed(1);
    return text.endsWith('.0')
        ? '${text.substring(0, text.length - 2)}s'
        : '${text}s';
  }

  ScreenGuardStatus copyWith({
    bool? isRunning,
    bool? isPausedScreenOff,
    bool? isStrictMode,
    bool? modelsReady,
    bool? modelLoaded,
    String? captureMode,
    int? pollingIntervalMs,
    int? framesCaptured,
    int? framesSkippedDiff,
    int? framesSkippedSecure,
    int? framesEvaluated,
    int? blocksTriggered,
    int? lastInferenceMs,
    double? lastMaxScore,
    String? lastTopLabel,
    String? lastForegroundApp,
    bool? lastScreenSecure,
    String? lastStopReason,
    bool? wasInterrupted,
    int? disableUnlockAtMillis,
    bool clearDisableUnlockAt = false,
    String? oemManufacturer,
  }) {
    return ScreenGuardStatus(
      isRunning: isRunning ?? this.isRunning,
      isPausedScreenOff: isPausedScreenOff ?? this.isPausedScreenOff,
      isStrictMode: isStrictMode ?? this.isStrictMode,
      modelsReady: modelsReady ?? this.modelsReady,
      modelLoaded: modelLoaded ?? this.modelLoaded,
      captureMode: captureMode ?? this.captureMode,
      pollingIntervalMs: pollingIntervalMs ?? this.pollingIntervalMs,
      framesCaptured: framesCaptured ?? this.framesCaptured,
      framesSkippedDiff: framesSkippedDiff ?? this.framesSkippedDiff,
      framesSkippedSecure: framesSkippedSecure ?? this.framesSkippedSecure,
      framesEvaluated: framesEvaluated ?? this.framesEvaluated,
      blocksTriggered: blocksTriggered ?? this.blocksTriggered,
      lastInferenceMs: lastInferenceMs ?? this.lastInferenceMs,
      lastMaxScore: lastMaxScore ?? this.lastMaxScore,
      lastTopLabel: lastTopLabel ?? this.lastTopLabel,
      lastForegroundApp: lastForegroundApp ?? this.lastForegroundApp,
      lastScreenSecure: lastScreenSecure ?? this.lastScreenSecure,
      lastStopReason: lastStopReason ?? this.lastStopReason,
      wasInterrupted: wasInterrupted ?? this.wasInterrupted,
      disableUnlockAtMillis: clearDisableUnlockAt
          ? null
          : (disableUnlockAtMillis ?? this.disableUnlockAtMillis),
      oemManufacturer: oemManufacturer ?? this.oemManufacturer,
    );
  }

  @override
  bool operator ==(Object other) {
    if (identical(this, other)) return true;
    return other is ScreenGuardStatus &&
        other.isRunning == isRunning &&
        other.isPausedScreenOff == isPausedScreenOff &&
        other.isStrictMode == isStrictMode &&
        other.modelsReady == modelsReady &&
        other.modelLoaded == modelLoaded &&
        other.captureMode == captureMode &&
        other.pollingIntervalMs == pollingIntervalMs &&
        other.framesCaptured == framesCaptured &&
        other.framesSkippedDiff == framesSkippedDiff &&
        other.framesSkippedSecure == framesSkippedSecure &&
        other.framesEvaluated == framesEvaluated &&
        other.blocksTriggered == blocksTriggered &&
        other.lastInferenceMs == lastInferenceMs &&
        other.lastMaxScore == lastMaxScore &&
        other.lastTopLabel == lastTopLabel &&
        other.lastForegroundApp == lastForegroundApp &&
        other.lastScreenSecure == lastScreenSecure &&
        other.lastStopReason == lastStopReason &&
        other.wasInterrupted == wasInterrupted &&
        other.disableUnlockAtMillis == disableUnlockAtMillis &&
        other.oemManufacturer == oemManufacturer;
  }

  @override
  int get hashCode => Object.hashAll([
    isRunning,
    isPausedScreenOff,
    isStrictMode,
    modelsReady,
    modelLoaded,
    captureMode,
    pollingIntervalMs,
    framesCaptured,
    framesSkippedDiff,
    framesSkippedSecure,
    framesEvaluated,
    blocksTriggered,
    lastInferenceMs,
    lastMaxScore,
    lastTopLabel,
    lastForegroundApp,
    lastScreenSecure,
    lastStopReason,
    wasInterrupted,
    disableUnlockAtMillis,
    oemManufacturer,
  ]);
}

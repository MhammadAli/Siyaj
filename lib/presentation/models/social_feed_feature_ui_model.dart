import 'package:flutter/material.dart';
import '../../core/theme/night_guard_colors.dart';
import '../../domain/entities/social_feed_feature.dart';

/// UI metadata describing each social & short-form content blocking feature.
class SocialFeedFeatureUiInfo {
  final String title;
  final String subtitle;
  final IconData icon;
  final Color accentColor;

  const SocialFeedFeatureUiInfo({
    required this.title,
    required this.subtitle,
    required this.icon,
    required this.accentColor,
  });
}

extension SocialFeedFeatureUiX on SocialFeedFeature {
  SocialFeedFeatureUiInfo get uiInfo => switch (this) {
    SocialFeedFeature.instagramReels => const SocialFeedFeatureUiInfo(
      title: 'Instagram Reels',
      subtitle: 'Blocks Reels viewer & tab while allowing comments',
      icon: Icons.movie_filter_outlined,
      accentColor: NightGuardColors.crimson,
    ),
    SocialFeedFeature.youtubeShorts => const SocialFeedFeatureUiInfo(
      title: 'YouTube Shorts',
      subtitle: 'Blocks Shorts in YouTube, ReVanced, Go, Music & browsers',
      icon: Icons.play_circle_outline_rounded,
      accentColor: NightGuardColors.amber,
    ),
    SocialFeedFeature.instagramSearch => const SocialFeedFeatureUiInfo(
      title: 'Instagram Search & Explore',
      subtitle: 'Blocks Instagram Search bar & Explore in app & browsers',
      icon: Icons.explore_off_outlined,
      accentColor: NightGuardColors.gold,
    ),
    SocialFeedFeature.snapchatStories => const SocialFeedFeatureUiInfo(
      title: 'Snapchat Stories & Spotlight',
      subtitle: 'Blocks Spotlight, Stories & Discover feeds',
      icon: Icons.amp_stories_outlined,
      accentColor: NightGuardColors.indigoSoft,
    ),
    SocialFeedFeature.snapchatWebView => const SocialFeedFeatureUiInfo(
      title: 'Snapchat In-App Browser',
      subtitle: 'Blocks embedded WebView pages inside Snapchat',
      icon: Icons.public_off_rounded,
      accentColor: NightGuardColors.emerald,
    ),
    SocialFeedFeature.tikTok => const SocialFeedFeatureUiInfo(
      title: 'TikTok (App & Web)',
      subtitle: 'Blocks TikTok, TikTok Lite, regional variants & tiktok.com',
      icon: Icons.music_video_rounded,
      accentColor: NightGuardColors.crimson,
    ),
  };
}

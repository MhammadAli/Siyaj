/// Accessibility-driven social media and short-form content blocking features.
enum SocialFeedFeature {
  instagramReels('block_insta_reels'),
  youtubeShorts('block_yt_shorts'),
  instagramSearch('block_insta_search'),
  snapchatStories('block_snapchat_stories'),
  snapchatWebView('block_snapchat_webview'),
  tikTok('block_tiktok');

  final String nativeKey;

  const SocialFeedFeature(this.nativeKey);
}

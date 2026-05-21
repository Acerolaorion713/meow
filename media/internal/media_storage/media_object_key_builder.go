package media_storage

import "fmt"

type MediaObjectKeyBuilder struct{}

func NewMediaObjectKeyBuilder() MediaObjectKeyBuilder {
	return MediaObjectKeyBuilder{}
}

func (b MediaObjectKeyBuilder) buildSourceKey(videoID string, ext string) string {
	return fmt.Sprintf("videos/%s/raw/source.%s", videoID, ext)
}

func (b MediaObjectKeyBuilder) buildRawSubtitleKey(videoID string, lang string, ext string) string {
	return fmt.Sprintf("videos/%s/raw/subtitles/%s.%s", videoID, lang, ext)
}

func (b MediaObjectKeyBuilder) buildHlsPlaylistKey(videoID string) string {
	return fmt.Sprintf("videos/%s/hls/master.m3u8", videoID)
}

func (b MediaObjectKeyBuilder) buildHlsSegmentKey(videoID string, segmentName string) string {
	return fmt.Sprintf("videos/%s/hls/%s", videoID, segmentName)
}

func (b MediaObjectKeyBuilder) buildPosterKey(videoID string) string {
	return fmt.Sprintf("videos/%s/poster/cover.jpg", videoID)
}

func (b MediaObjectKeyBuilder) buildFrameKey(videoID string, index int) string {
	return fmt.Sprintf("videos/%s/frames/frame_%06d.jpg", videoID, index)
}

func (b MediaObjectKeyBuilder) buildFrameKeyFromName(videoID string, fileName string) string {
	return fmt.Sprintf("videos/%s/frames/%s", videoID, fileName)
}

func (b MediaObjectKeyBuilder) buildSubtitleKey(videoID string, lang string) string {
	return fmt.Sprintf("videos/%s/subtitles/%s.vtt", videoID, lang)
}

func (b MediaObjectKeyBuilder) buildOutputPrefix(videoID string) string {
	return fmt.Sprintf("videos/%s/", videoID)
}

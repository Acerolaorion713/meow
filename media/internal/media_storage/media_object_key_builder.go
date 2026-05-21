package media_storage

import "fmt"

type MediaObjectKeyBuilder struct{}

func NewMediaObjectKeyBuilder() MediaObjectKeyBuilder {
	return MediaObjectKeyBuilder{}
}

func (b MediaObjectKeyBuilder) buildSourceKey(videoID string, ext string) string {
	return fmt.Sprintf("videos/%s/raw/source.%s", videoID, ext)
}

func (b MediaObjectKeyBuilder) buildHlsKey(videoID string) string {
	return fmt.Sprintf("videos/%s/hls/master.m3u8", videoID)
}

func (b MediaObjectKeyBuilder) buildPosterKey(videoID string) string {
	return fmt.Sprintf("videos/%s/poster/cover.jpg", videoID)
}

func (b MediaObjectKeyBuilder) buildFrameKey(videoID string, index int) string {
	return fmt.Sprintf("videos/%s/frames/frame_%06d.jpg", videoID, index)
}

func (b MediaObjectKeyBuilder) buildSubtitleKey(videoID string, lang string) string {
	return fmt.Sprintf("videos/%s/subtitles/%s.vtt", videoID, lang)
}

func (b MediaObjectKeyBuilder) buildOutputPrefix(videoID string) string {
	return fmt.Sprintf("videos/%s/", videoID)
}

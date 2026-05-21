package ffmpeg_executor

import (
	"bufio"
	"bytes"
	"context"
	"fmt"
	"math"
	"os"
	"os/exec"
	"path/filepath"
)

type FfmpegExecutor struct {
	binaryPath string
	newCommand func(ctx context.Context, name string, args ...string) *exec.Cmd
}

func NewFfmpegExecutor(binaryPath string) *FfmpegExecutor {
	return &FfmpegExecutor{
		binaryPath: binaryPath,
		newCommand: func(ctx context.Context, name string, args ...string) *exec.Cmd {
			return exec.CommandContext(ctx, name, args...)
		},
	}
}

func (e *FfmpegExecutor) TranscodeHls720p(ctx context.Context, request TranscodeHlsRequest, onProgress func(int) error) error {
	if _, err := exec.LookPath(e.binaryPath); err != nil {
		return err
	}
	if err := ctx.Err(); err != nil {
		return err
	}

	args := []string{
		"-y",
		"-i", request.InputPath,
		"-vf", "scale=-2:min(720\\,ih)",
		"-c:v", "libx264",
		"-c:a", "aac",
		"-hls_time", "4",
		"-hls_playlist_type", "vod",
		"-start_number", "1",
		"-hls_segment_filename", request.SegmentPath,
		"-progress", "pipe:1",
		request.PlaylistPath,
	}
	cmd := e.newCommand(ctx, e.binaryPath, args...)
	stdout, err := cmd.StdoutPipe()
	if err != nil {
		return err
	}
	var stderr bytes.Buffer
	cmd.Stderr = &stderr

	if err := cmd.Start(); err != nil {
		return err
	}

	parser := NewFfmpegProgressParser(request.DurationSeconds)
	scanner := bufio.NewScanner(stdout)
	for scanner.Scan() {
		progress, ok := parser.ParseLine(scanner.Text())
		if ok && onProgress != nil {
			if err := onProgress(progress); err != nil {
				return err
			}
		}
	}
	if err := scanner.Err(); err != nil {
		if cancelErr := ctx.Err(); cancelErr != nil {
			return cancelErr
		}
		return err
	}

	if err := cmd.Wait(); err != nil {
		if cancelErr := ctx.Err(); cancelErr != nil {
			return cancelErr
		}
		return fmt.Errorf("ffmpeg failed: %w: %s", err, summarize(stderr.String()))
	}
	return nil
}

func (e *FfmpegExecutor) ExtractDefaultCover(ctx context.Context, inputPath string, coverPath string, durationSeconds float64) error {
	if _, err := exec.LookPath(e.binaryPath); err != nil {
		return err
	}
	if err := ctx.Err(); err != nil {
		return err
	}
	seekSeconds := 1.0
	if durationSeconds < 1.0 {
		seekSeconds = 0
	}
	if err := os.MkdirAll(filepath.Dir(coverPath), 0o755); err != nil {
		return err
	}
	args := []string{
		"-y",
		"-ss", fmt.Sprintf("%.3f", seekSeconds),
		"-i", inputPath,
		"-frames:v", "1",
		coverPath,
	}
	cmd := e.newCommand(ctx, e.binaryPath, args...)
	var stderr bytes.Buffer
	cmd.Stderr = &stderr
	if err := cmd.Run(); err != nil {
		if cancelErr := ctx.Err(); cancelErr != nil {
			return cancelErr
		}
		return fmt.Errorf("ffmpeg extract default cover failed: %w: %s", err, summarize(stderr.String()))
	}
	if err := ctx.Err(); err != nil {
		return err
	}
	return nil
}

func (e *FfmpegExecutor) ExtractTimelineFrames(ctx context.Context, inputPath string, framePatternPath string, durationSeconds float64, frameCount int) error {
	if _, err := exec.LookPath(e.binaryPath); err != nil {
		return err
	}
	if err := ctx.Err(); err != nil {
		return err
	}
	if frameCount <= 0 {
		frameCount = 5
	}
	timestamps := buildTimelineFrameTimestamps(durationSeconds, frameCount)
	if len(timestamps) == 0 {
		return fmt.Errorf("no timeline timestamps generated")
	}
	if err := os.MkdirAll(filepath.Dir(framePatternPath), 0o755); err != nil {
		return err
	}
	for index, ts := range timestamps {
		if err := ctx.Err(); err != nil {
			return err
		}
		framePath := fmt.Sprintf(framePatternPath, index+1)
		args := []string{
			"-y",
			"-ss", fmt.Sprintf("%.3f", ts),
			"-i", inputPath,
			"-frames:v", "1",
			framePath,
		}
		cmd := e.newCommand(ctx, e.binaryPath, args...)
		var stderr bytes.Buffer
		cmd.Stderr = &stderr
		if err := cmd.Run(); err != nil {
			if cancelErr := ctx.Err(); cancelErr != nil {
				return cancelErr
			}
			return fmt.Errorf("ffmpeg extract timeline frame failed at %.3fs: %w: %s", ts, err, summarize(stderr.String()))
		}
	}
	if err := ctx.Err(); err != nil {
		return err
	}
	return nil
}

func buildTimelineFrameTimestamps(durationSeconds float64, frameCount int) []float64 {
	if durationSeconds <= 0 || frameCount <= 1 {
		return []float64{0}
	}
	maxSamples := frameCount
	if durationSeconds < float64(frameCount) {
		maxSamples = int(math.Max(1, math.Floor(durationSeconds)))
	}
	if maxSamples <= 1 {
		return []float64{0}
	}
	step := durationSeconds / float64(maxSamples+1)
	timestamps := make([]float64, 0, maxSamples)
	for i := 1; i <= maxSamples; i++ {
		timestamps = append(timestamps, step*float64(i))
	}
	return timestamps
}

type TranscodeHlsRequest struct {
	InputPath       string
	PlaylistPath    string
	SegmentPath     string
	DurationSeconds float64
}

package media_storage

import (
	"context"

	"github.com/Aromatic05/Meow/media/internal/ffmpeg_executor"
	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
)

type MediaStorage interface {
	PrepareWorkspace(ctx context.Context, plan pipeline_model.PipelinePlan) (MediaWorkspacePaths, error)
	GetWorkspacePaths(plan pipeline_model.PipelinePlan) MediaWorkspacePaths
	ReadProbeInfo(ctx context.Context, plan pipeline_model.PipelinePlan) (ffmpeg_executor.ProbeInfo, error)
	VerifyMediaOutputs(ctx context.Context, plan pipeline_model.PipelinePlan) error
	PublishMediaVersion(ctx context.Context, plan pipeline_model.PipelinePlan) error
}

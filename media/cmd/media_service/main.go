package main

import (
	"fmt"
	"os"

	"github.com/Aromatic05/Meow/media/internal/config"
	"github.com/Aromatic05/Meow/media/internal/media_storage"
)

func main() {
	mediaConfig := config.Load()

	if _, err := media_storage.Initialize(mediaConfig.Storage); err != nil {
		fmt.Fprintf(os.Stderr, "media runtime initialization failed: %v\n", err)
		os.Exit(1)
	}

	fmt.Println("media service initialized")
	fmt.Printf("media home: %s\n", mediaConfig.Runner.MediaHome)
	fmt.Printf("socket path: %s\n", mediaConfig.Runner.SocketPath)
	fmt.Printf("state path: %s\n", mediaConfig.Runner.StatePath)
}

export interface TutorialStep {
    id: string
    time: number
    timeString: string
    title: string
    description: string
    imageUrl?: string
    codeSnippet?: string
}

export interface Video {
    id: string
    title: string
    thumbnail: string
    channel: {
        name: string
        avatar: string
    }
    views: string
    publishedAt: string
    duration: string
    description: string
    steps: TutorialStep[]
}

export const videos: Video[] = [
    {
        id: 'v1',
        title: 'Full Stack React & Node.js Tutorial for Beginners',
        thumbnail:
            'https://images.unsplash.com/photo-1509701852059-c221a6f1e878?ixlib=rb-4.1.0&q=80&w=1080',
        channel: {
            name: 'CodeMaster',
            avatar: 'https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?w=150&q=80',
        },
        views: '1.2M',
        publishedAt: '2 months ago',
        duration: '45:20',
        description:
            'Learn how to build a full-stack web application from scratch using React, Node.js, and MongoDB. This step-by-step tutorial covers everything from setting up the environment to deploying the app.',
        steps: [
            {
                id: 's1',
                time: 0,
                timeString: '0:00',
                title: 'Introduction & Setup',
                description:
                    "Overview of the project and setting up the development environment. We'll install Node.js, MongoDB, and create our React app.",
            },
            {
                id: 's2',
                time: 300,
                timeString: '5:00',
                title: 'Initialize Backend',
                description:
                    'Setting up the Express server and connecting to MongoDB. Make sure you have your connection string ready.',
                codeSnippet:
                    "const express = require('express');\nconst app = express();\n\napp.listen(3000, () => console.log('Server running on port 3000'));",
            },
            {
                id: 's3',
                time: 900,
                timeString: '15:00',
                title: 'Creating API Routes',
                description:
                    "Building the REST API endpoints for our application. We'll handle GET, POST, PUT, and DELETE requests.",
            },
            {
                id: 's4',
                time: 1800,
                timeString: '30:00',
                title: 'Frontend with React',
                description:
                    'Building the user interface using React hooks and components. We will fetch data from our backend.',
                imageUrl: 'https://images.unsplash.com/photo-1633356122544-f134324a6cee?w=800&q=80',
            },
        ],
    },
    {
        id: 'v2',
        title: 'Mastering UI/UX Design in Figma: Complete Guide',
        thumbnail:
            'https://images.unsplash.com/photo-1642132652806-8aa09801c2ab?ixlib=rb-4.1.0&q=80&w=1080',
        channel: {
            name: 'DesignPro',
            avatar: 'https://images.unsplash.com/photo-1494790108377-be9c29b29330?w=150&q=80',
        },
        views: '850K',
        publishedAt: '1 week ago',
        duration: '32:15',
        description:
            'Dive deep into Figma with this comprehensive UI/UX design tutorial. Learn auto-layout, components, variants, and prototyping to create stunning interfaces.',
        steps: [
            {
                id: 's1',
                time: 0,
                timeString: '0:00',
                title: 'Figma Interface Overview',
                description: 'Getting familiar with the Figma workspace, tools, and panels.',
            },
            {
                id: 's2',
                time: 420,
                timeString: '7:00',
                title: 'Auto Layout Magic',
                description:
                    'Learn how to use Auto Layout to create responsive designs that adapt to different screen sizes.',
                imageUrl: 'https://images.unsplash.com/photo-1611162617474-5b21e879e113?w=800&q=80',
            },
            {
                id: 's3',
                time: 1200,
                timeString: '20:00',
                title: 'Components & Variants',
                description:
                    'Creating a robust design system using components and variants to keep your designs consistent.',
            },
        ],
    },
    {
        id: 'v3',
        title: 'How to Bake the Perfect Chocolate Cake',
        thumbnail:
            'https://images.unsplash.com/photo-1614567106563-cbeede6d789d?ixlib=rb-4.1.0&q=80&w=1080',
        channel: {
            name: 'Sweet Kitchen',
            avatar: 'https://images.unsplash.com/photo-1438761681033-6461ffad8d80?w=150&q=80',
        },
        views: '2.5M',
        publishedAt: '5 months ago',
        duration: '18:40',
        description:
            "A fail-proof recipe for the most moist and decadent chocolate cake you'll ever bake.",
        steps: [
            {
                id: 's1',
                time: 0,
                timeString: '0:00',
                title: 'Gathering Ingredients',
                description:
                    "You'll need flour, sugar, cocoa powder, baking soda, eggs, buttermilk, and warm water. Pre-heat oven to 350°F (175°C).",
            },
            {
                id: 's2',
                time: 180,
                timeString: '3:00',
                title: 'Mixing Dry Ingredients',
                description:
                    'Sift together all the dry ingredients into a large bowl to ensure there are no lumps.',
            },
            {
                id: 's3',
                time: 450,
                timeString: '7:30',
                title: 'Adding Wet Ingredients',
                description:
                    "Gradually add eggs, buttermilk, and warm water. Mix until just combined. Don't overmix!",
            },
            {
                id: 's4',
                time: 720,
                timeString: '12:00',
                title: 'Baking',
                description:
                    'Pour batter into greased pans and bake for 30-35 minutes. Check with a toothpick.',
                imageUrl: 'https://images.unsplash.com/photo-1578985545062-69928b1d9587?w=800&q=80',
            },
        ],
    },
    {
        id: 'v4',
        title: 'Advanced Video Editing in Premiere Pro',
        thumbnail:
            'https://images.unsplash.com/photo-1614963326505-843868e1d83a?ixlib=rb-4.1.0&q=80&w=1080',
        channel: {
            name: 'CineTools',
            avatar: 'https://images.unsplash.com/photo-1500648767791-00dcc994a43e?w=150&q=80',
        },
        views: '420K',
        publishedAt: '3 weeks ago',
        duration: '25:10',
        description:
            'Elevate your video editing skills with these advanced Premiere Pro techniques, including color grading and masking.',
        steps: [
            {
                id: 's1',
                time: 0,
                timeString: '0:00',
                title: 'Workspace Setup',
                description: 'Optimizing your Premiere Pro workspace for faster editing workflows.',
            },
            {
                id: 's2',
                time: 300,
                timeString: '5:00',
                title: 'Color Grading with Lumetri',
                description: 'Using the Lumetri Color panel to achieve a cinematic look.',
                imageUrl: 'https://images.unsplash.com/photo-1574717024653-61fd2cf4d44d?w=800&q=80',
            },
            {
                id: 's3',
                time: 900,
                timeString: '15:00',
                title: 'Advanced Masking',
                description: 'Creating dynamic transitions using pen tool masking.',
            },
        ],
    },
    {
        id: 'v5',
        title: 'DIY Woodworking: Build a Coffee Table',
        thumbnail:
            'https://images.unsplash.com/photo-1760378367757-af1a1a7f062e?ixlib=rb-4.1.0&q=80&w=1080',
        channel: {
            name: 'CraftsMan',
            avatar: 'https://images.unsplash.com/photo-1599566150163-29194dcaad36?w=150&q=80',
        },
        views: '980K',
        publishedAt: '1 year ago',
        duration: '55:00',
        description: 'Build a beautiful and sturdy coffee table using basic tools and materials.',
        steps: [
            {
                id: 's1',
                time: 0,
                timeString: '0:00',
                title: 'Materials and Tools',
                description: 'List of all wood cuts and tools needed for the project.',
            },
            {
                id: 's2',
                time: 600,
                timeString: '10:00',
                title: 'Building the Frame',
                description: 'Assembling the base frame using pocket hole screws.',
            },
            {
                id: 's3',
                time: 1800,
                timeString: '30:00',
                title: 'Attaching the Top',
                description: 'Securing the table top to the frame and sanding.',
            },
            {
                id: 's4',
                time: 2700,
                timeString: '45:00',
                title: 'Staining and Finishing',
                description: 'Applying stain and a protective clear coat.',
                imageUrl: 'https://images.unsplash.com/photo-1592078615290-033ee584e267?w=800&q=80',
            },
        ],
    },
    {
        id: 'v6',
        title: 'First Piano Lesson: Learn to Play in 30 Minutes',
        thumbnail:
            'https://images.unsplash.com/photo-1742446209420-fe85cd96d1d0?ixlib=rb-4.1.0&q=80&w=1080',
        channel: {
            name: 'KeysAcademy',
            avatar: 'https://images.unsplash.com/photo-1527980965255-d3b416303d12?w=150&q=80',
        },
        views: '3.1M',
        publishedAt: '8 months ago',
        duration: '30:45',
        description:
            'Start your musical journey! Learn the basics of playing the piano, including posture, hand position, and your first song.',
        steps: [
            {
                id: 's1',
                time: 0,
                timeString: '0:00',
                title: 'Posture and Hand Position',
                description:
                    'How to sit at the piano and position your hands properly to avoid strain.',
            },
            {
                id: 's2',
                time: 300,
                timeString: '5:00',
                title: 'The White Keys',
                description: 'Learning the names of the white keys (A-B-C-D-E-F-G).',
            },
            {
                id: 's3',
                time: 900,
                timeString: '15:00',
                title: 'Playing Your First Scale',
                description: 'Practicing the C major scale with the right hand.',
            },
            {
                id: 's4',
                time: 1500,
                timeString: '25:00',
                title: 'Simple Melody',
                description: "Putting it all together to play 'Ode to Joy'.",
                imageUrl: 'https://images.unsplash.com/photo-1552422535-c45813c61732?w=800&q=80',
            },
        ],
    },
]

export function getVideoById(id: string): Video | undefined {
    return videos.find((v) => v.id === id)
}

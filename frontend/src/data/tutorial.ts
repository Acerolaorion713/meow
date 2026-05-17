export interface TutorialParagraph {
    time: number
    text: string
}

export interface TutorialPage {
    page: number
    title: string
    tldr: string
    paragraphs: TutorialParagraph[]
}

export const mockTutorialPages: TutorialPage[] = [
    {
        page: 1,
        title: 'Chapter 1: Setup & Initialization',
        tldr: 'Install Node.js, create the React app, and connect MongoDB. This is the foundation of the application.',
        paragraphs: [
            {
                time: 0,
                text: 'Welcome to this full stack tutorial. We will be building a complete web app.',
            },
            { time: 10, text: 'First, make sure Node.js is installed. Open your terminal.' },
            { time: 20, text: 'Run npx create-react-app. This might take a few minutes.' },
            {
                time: 30,
                text: 'Clean up the boilerplate files from src/ directory to start fresh.',
            },
        ],
    },
    {
        page: 2,
        title: 'Chapter 2: Backend API',
        tldr: 'Create an Express server and define REST API routes to serve the frontend.',
        paragraphs: [
            { time: 40, text: "Now let's setup Express. Create a new folder named server." },
            { time: 55, text: 'Initialize npm and install express and mongoose.' },
            { time: 70, text: 'Create your index.js file and listen on port 3000.' },
            {
                time: 85,
                text: 'Define the /api/users endpoint to fetch user data from the database.',
            },
        ],
    },
    {
        page: 3,
        title: 'Chapter 3: UI Design',
        tldr: 'Build the frontend UI with React and Tailwind CSS.',
        paragraphs: [
            { time: 90, text: 'Back in our React app, install Tailwind CSS via npm.' },
            { time: 110, text: "Let's create the Header component with a nice blue gradient." },
            {
                time: 130,
                text: 'Next, we will map over our data and render a list of elegant cards.',
            },
            {
                time: 150,
                text: "And that's it! You have a fully functioning, beautiful application.",
            },
        ],
    },
]

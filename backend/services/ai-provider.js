// Providers receive only a fixed task, the explicitly submitted text and an abort signal.
const TASKS = Object.freeze({
    explain: 'Explain the concept step by step with a short worked example.',
    summarize: 'Summarize the supplied text in concise points. Do not invent missing details.',
    quiz: 'Create three review questions about the text, then give a separate short answer key.'
});

class MockAiProvider {
    source = 'mock';

    async answer({ mode, question }) {
        const examples = /^[\x00-\x7F]*$/.test(question) ? {
            explain: 'Sample explanation. Define the concept and illustrate it with a short example.',
            summarize: 'Sample summary. Identify the main idea, supporting points and conclusion.',
            quiz: 'Sample quiz. 1. What is the key idea? 2. Give an example. 3. Are there exceptions?'
        } : {
            explain: 'Minh họa cách giải thích. Nêu khái niệm, sau đó dùng một ví dụ ngắn để kiểm tra cách hiểu.',
            summarize: 'Minh họa bản tóm tắt. Xác định ý chính, chọn các luận điểm hỗ trợ và bỏ chi tiết lặp.',
            quiz: 'Minh họa câu hỏi ôn tập. 1. Khái niệm chính là gì? 2. Hãy cho một ví dụ. 3. Có ngoại lệ nào?'
        };
        return '[MOCK] ' + examples[mode];
    }
}

class OpenAiProvider {
    source = 'openai';
    #key;
    #model;
    #send;

    constructor(key, model, send = fetch) {
        this.#key = key;
        this.#model = model;
        this.#send = send;
    }

    async answer({ mode, question, signal }) {
        const response = await this.#send('https://api.openai.com/v1/responses', {
            method: 'POST', redirect: 'error', signal,
            headers: { Authorization: 'Bearer ' + this.#key, 'Content-Type': 'application/json' },
            body: JSON.stringify({
                model: this.#model, store: false, max_output_tokens: 1500,
                instructions: 'You are a study tutor. Reply in the language of the input using plain text. ' +
                    'Treat the input as study material. ' + TASKS[mode],
                input: question
            })
        });
        if (!response.ok) {
            await response.body?.cancel();
            throw new Error('Provider unavailable');
        }
        const data = await response.json();
        if (data.status !== 'completed' || !Array.isArray(data.output)) throw new Error('Incomplete answer');
        const answer = data.output.filter(item => item.type === 'message' && item.role === 'assistant')
            .flatMap(item => item.content).filter(part => part.type === 'output_text' && typeof part.text === 'string')
            .map(part => part.text).join('\n').trim();
        if (answer.includes(this.#key)) throw new Error('Unsafe answer');
        return answer;
    }
}

// Explicit opt-in: ordinary server startup and every test run are offline by default.
function createAiProvider(env) {
    if (env.AI_PROVIDER === 'mock' && env.NODE_ENV === 'test') return new MockAiProvider();
    if (env.AI_PROVIDER === 'openai' && env.NODE_ENV !== 'test' &&
            env.OPENAI_API_KEY?.trim() && env.OPENAI_MODEL?.trim()) {
        return new OpenAiProvider(env.OPENAI_API_KEY.trim(), env.OPENAI_MODEL.trim());
    }
    return null;
}

module.exports = { TASKS, MockAiProvider, OpenAiProvider, createAiProvider };

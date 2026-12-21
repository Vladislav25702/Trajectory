from flask import Flask, request, jsonify
from transformers import pipeline
import traceback

app = Flask(__name__)

# Загружаем модель. Если она не загрузится, сервис упадет при старте.
try:
    ner_pipeline = pipeline("ner", model="DeepPavlov/rubert-base-cased", aggregation_strategy="simple")
    print("✅ Модель RuBERT загружена")
except Exception as e:
    print(f"❌ Ошибка загрузки модели: {e}")
    ner_pipeline = None

@app.route('/extract', methods=['POST'])
def extract():
    try:
        data = request.json
        text = data.get('text', '')
        
        if not text or not ner_pipeline:
            return jsonify({"skills": []})
            
        results = ner_pipeline(text)
        
        skills = []
        for res in results:
            if res['entity_group'] in ['MISC', 'ORG']:
                skills.append(res['word'])
        
        return jsonify({"skills": list(set(skills))})
    except Exception as e:
        # Возвращаем JSON с ошибкой, а не HTML
        print(f"❌ Ошибка при обработке: {e}")
        traceback.print_exc()
        return jsonify({"error": str(e), "skills": []}), 500

if __name__ == '__main__':
    app.run(host='0.0.0.0', port=5000)
from transformers import AutoModel
import torch

# 1. Загружаем модель
model = AutoModel.from_pretrained("cointegrated/rubert-tiny2")

# 2. Переводим в режим инференса (важно!)
model.eval()

# 3. Сохраняем как объект (DJL поймет это)
torch.save(model, "C:/models/rubert-tiny2/rubert-tiny2.pt")

print("✅ Модель сохранена как объект. Теперь DJL сможет её загрузить.")
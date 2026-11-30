# Как обновляться из оригинального репозитория

Это **форк**: https://github.com/breezy-weather/breezy-weather → https://github.com/moseszz007/breezy-weather

## Настроенные remote-репозитории

| remote     | адрес                                              | назначение                          |
|------------|----------------------------------------------------|-------------------------------------|
| `origin`   | `moseszz007/breezy-weather`                        | сюда пушим свои изменения           |
| `upstream` | `breezy-weather/breezy-weather`                    | отсюда только забираем обновления   |

Push в `upstream` намеренно отключён (`PUSH-DISABLED-use-origin`), чтобы случайно не отправить свои коммиты в оригинал.

## Правила, чтобы обновления проходили без боли

1. Свои изменения делайте **небольшими коммитами** с понятными сообщениями.
2. Не переписывайте историю (`git push --force`), не делайте `git reset --hard` после публикации.
3. Старайтесь не трогать чужие файлы без необходимости: чем меньше пересечений с `upstream`, тем меньше конфликтов.
4. Перед обновлением всегда есть резервная ветка (скрипт создаёт её автоматически).

## Обновление (ручной способ)

```powershell
cd BreezyWeather

git config user.name  "Ваше Имя"          # один раз на репозиторий
git config user.email "you@example.com"

git checkout main
git branch backup-$(Get-Date -Format yyyyMMdd)   # страховка

git fetch upstream
git merge upstream/main                          # или: git rebase upstream/main

# если были конфликты — исправить, затем:
git add -A
git commit                                       # merge завершается коммитом
```

Если что-то пошло не так:

```powershell
git merge --abort                 # отменить merge
git checkout main                 # вернуться на main
git reset --hard backup-20260101  # вернуть состояние до обновления
```

## Обновление (скрипт)

```powershell
cd BreezyWeather
powershell -ExecutionPolicy Bypass -File .\sync-upstream.ps1
```

Скрипт делает: резервную ветку → `fetch upstream` → `merge upstream/main` → откат при конфликте с понятным сообщением.

## Отправка своих изменений на GitHub

```powershell
git push origin main
```

При первом push Git Credential Manager откроет окно входа в GitHub — авторизуйтесь один раз, токен сохранится в диспетчере учётных данных Windows.

## Если хочется совсем чистой истории

Вместо `merge` можно держать свои правки в отдельной ветке:

```powershell
git checkout -b my-changes      # ваши изменения живут здесь
git fetch upstream
git rebase upstream/main        # переставить свои коммиты поверх обновлений
git push origin my-changes --force-with-lease
```

`--force-with-lease` безопаснее обычного `--force`: он не затрёт чужие изменения, если ветка успела обновиться.

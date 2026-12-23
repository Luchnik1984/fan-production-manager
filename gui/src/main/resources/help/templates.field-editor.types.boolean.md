---
id: templates.field-editor.types.boolean
title: BOOLEAN — да/нет
parent: templates.field-editor.types
order: 104
admin: false
---

### НАЗНАЧЕНИЕ
- Флажок: отмечен — true, снят — false. 
- Для признаков: шумоизолированное исполнение,взрывозащита, общее назначение.

#### ПРИМЕР
- Поле «Шумоизолированное исполнение», ключ soundproof, BOOLEAN, значение по умолчанию false.
- В формуле: FIELD('soundproof') = true ? "-Sh" : "" — добавит -Sh только для отмеченного.

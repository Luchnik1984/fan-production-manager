-- ============================================================================
-- V26__add_fan_preset.sql
-- US10.8: пресет «Вентилятор VRK-PatAIR-P».
--
-- Вентилятор собирает маркировку из собственных полей (серия, тип,
-- типоразмер, шумоизоляция, климат) и из данных выбранной карточки
-- мотор-колеса: код колеса (FC280/BC500) и код двигателя (4D/EC3).
--
-- Поля мотор-колеса подставляются через pullFrom в скрытые поля mw*,
-- затем из них вычисляются wheelCode и motorCode.
-- ============================================================================

INSERT INTO field_preset (name, description, fields_json, marking_rule_json, is_system, created_at, created_by)
VALUES (
    'Вентилятор VRK-PatAIR-P',
    'Вентилятор VRK-PatAIR типа P: типоразмер, шумоизоляция, мотор-колесо, климат',
    $json$
    [
      {"key":"name","label":"Наименование","type":"TEXT","required":false,"defaultValue":"Вентилятор канальный","group":"Основные","displayOrder":0},
      {"key":"fanType","label":"Тип","type":"TEXT","required":true,"defaultValue":"VRK-PatAIR","group":"Основные","displayOrder":1},
      {"key":"series","label":"Серия","type":"TEXT","required":true,"defaultValue":"P","group":"Основные","displayOrder":2},
      {"key":"fanSize","label":"Типоразмер","type":"TEXT","required":true,"hint":"Например: 60-30","group":"Основные","displayOrder":3},
      {"key":"soundproof","label":"Шумоизолированное исполнение","type":"BOOLEAN","required":false,"defaultValue":"false","group":"Основные","displayOrder":4},
      {"key":"motorWheel","label":"Мотор-колесо","type":"SELECTABLE","required":true,
       "referenceType":"MOTOR_WHEEL","addToProduct":true,
       "pullFrom":{"bladeType":"mwBladeType","size":"mwSize","poles":"mwPoles","voltageCode":"mwVoltageCode","motorVoltageType":"mwVoltageType","phaseCount":"mwPhaseCount","fullMarking":"mwFullMarking"},
       "group":"Основные","displayOrder":5},
      {"key":"mwheelMarking","label":"Маркировка мотор-колеса","type":"COMPUTED","required":false,
       "formula":"mwFullMarking","group":"Основные","displayOrder":6},
      {"key":"mwBladeType","label":"Тип лопастей (МК)","type":"HIDDEN","required":false,"group":"Данные мотор-колеса","displayOrder":10},
      {"key":"mwSize","label":"Размер колеса (МК)","type":"HIDDEN","required":false,"group":"Данные мотор-колеса","displayOrder":11},
      {"key":"mwPoles","label":"Полюса (МК)","type":"HIDDEN","required":false,"group":"Данные мотор-колеса","displayOrder":12},
      {"key":"mwVoltageCode","label":"Код напряжения (МК)","type":"HIDDEN","required":false,"group":"Данные мотор-колеса","displayOrder":13},
      {"key":"mwVoltageType","label":"Тип электродвигателя (МК)","type":"HIDDEN","required":false,"group":"Данные мотор-колеса","displayOrder":14},
      {"key":"mwPhaseCount","label":"Количество фаз (МК)","type":"HIDDEN","required":false,"group":"Данные мотор-колеса","displayOrder":15},
      {"key":"mwFullMarking","label":"Полная маркировка (МК)","type":"HIDDEN","required":false,"group":"Данные мотор-колеса","displayOrder":16},
      {"key":"wheelCode","label":"Код колеса","type":"COMPUTED","required":false,
       "formula":"(mwBladeType = \"вперёдзагнутые (FC)\" ? \"FC\" : \"BC\") & mwSize",
       "group":"Маркировка","displayOrder":20},
      {"key":"motorCode","label":"Код двигателя","type":"COMPUTED","required":false,
       "formula":"mwVoltageType = \"Асинхронный (AC)\" ? mwPoles & mwVoltageCode : \"EC\" & mwPhaseCount",
       "group":"Маркировка","displayOrder":21},
      {"key":"climate","label":"Климатическое исполнение","type":"TEXT","required":false,"hint":"Например: У2","group":"Маркировка","displayOrder":22},
      {"key":"fullMarking","label":"Полная маркировка","type":"TEXT","required":true,"group":"Маркировка","displayOrder":30}
    ]
    $json$::jsonb,
    $rule$
    {"sequence":[
      {"type":"FIELD","fieldKey":"fanType"},
      {"type":"LITERAL","value":"-"},
      {"type":"FIELD","fieldKey":"series"},
      {"type":"LITERAL","value":"-"},
      {"type":"FIELD","fieldKey":"fanSize"},
      {"type":"CONDITION","condition":{"field":"soundproof","operator":"EQUALS","value":true},
       "then":[{"type":"LITERAL","value":"-Sh"}],"otherwise":[]},
      {"type":"LITERAL","value":"-"},
      {"type":"FIELD","fieldKey":"wheelCode"},
      {"type":"LITERAL","value":"-"},
      {"type":"FIELD","fieldKey":"motorCode"},
      {"type":"CONDITION","condition":{"field":"climate","operator":"NOT_EMPTY"},
       "then":[{"type":"LITERAL","value":"-"},{"type":"FIELD","fieldKey":"climate"}],"otherwise":[]}
    ]}
    $rule$::jsonb,
    TRUE, NOW(), 'system'
);

# 0010 — Segurança: nenhum dado sensível de cartão no app

**Status:** aceita

## Contexto

Em SmartPOS, a leitura do cartão, o PIN e a criptografia ficam no kernel EMV e no módulo seguro do terminal, sob responsabilidade da adquirente (PCI PTS). O app de checkout não precisa, e não deve, ver PAN, trilha, CVV ou PIN. Qualquer dado desses no app trairia o escopo PCI e viraria um problema de conformidade.

## Decisão

- **O contrato só tem o mínimo.** `CardInfo` carrega bandeira e últimos 4 dígitos, e o construtor recusa qualquer coisa que não sejam exatamente 4 dígitos (um PAN inteiro passado por engano falha na hora). `toString()` mostra só o mascarado, para não aparecer em log.
- **Nada além disso é persistido.** A tabela guarda bandeira, últimos 4 dígitos, código de autorização e NSU, dados que já saem impressos no comprovante.
- **Sem backup.** `android:allowBackup="false"`, `dataExtractionRules` e `fullBackupContent` excluindo tudo: o histórico do terminal não vai para a nuvem do Google nem para outro aparelho.
- **Sem tráfego em claro.** `usesCleartextTraffic="false"` e `network_security_config` com `cleartextTrafficPermitted="false"`, confiando só nas CAs do sistema.
- **Sem segredos no repositório.** Não há chave, token ou endpoint real. O backend é simulado e aponta para um domínio `.invalid`.
- **Release com R8** (`isMinifyEnabled = true`).

## Alternativas consideradas

- **Guardar o PAN cifrado para facilitar estorno.** O estorno usa código de autorização e NSU; o PAN não é necessário e colocaria o app em escopo PCI DSS.
- **Cifrar o banco com SQLCipher.** Não há dado sensível de cartão para proteger. Pode fazer sentido para dados do estabelecimento, conforme a política do cliente.
- **Certificate pinning.** Relevante com backend real; aqui não há host real para fixar. Entraria junto com o backend de produção.

## Consequências

- Quem extrair o banco do terminal encontra apenas o que já está no comprovante impresso.
- O lojista perde o histórico se o terminal for resetado; em produção o backend de liquidação é a cópia de referência.

# Satsendringsrutine for barnetilsyn

## Plan for januar 2027

[Stortinget vedtok 16. desember 2026](https://www.stortinget.no/no/Saker-og-publikasjoner/Publikasjoner/Referater/Stortinget/2026-2027/refs-202627-12-16/?m=5&c=False#2026-12-16-2) nye makssatser fra 1. januar 2027. EF Sak bruker månedsbeløp: 5 027 kr for ett barn, 6 557 kr for to barn og 7 432 kr for tre eller flere barn.

1. Avtal to uttrekk med M.S før prodsetting. Bruk `2027-01-01` som nedre grense for `stonad_tom` i begge uttrekkene.
2. Bruk 2026-satsene (4 895, 6 385 og 7 237 kr) i det første uttrekket for å finne kandidater blant iverksatte vedtak. Kontroller antall barn og beregningsgrunnlaget sammen med fag. Sjekk også andeler med fradrag for tilleggsstønad: fradraget trekkes etter at makssatsen er brukt, så utbetalt beløp kan ligge under den gamle makssatsen selv om andelen er berørt.
3. Gå gjennom pågående behandlinger med beregnede andeler fra januar 2027 eller senere. Beregn berørte behandlinger på nytt før de besluttes, og sjekk at vedtak, beløp og brev samsvarer. Behandlinger uten beregnede andeler er ikke med i uttrekket og skal bruke nye satser når de beregnes etter prodsetting.
4. Test i dev med `familie.ef.sak.bruk-nye-maxsatser` av. Sjekk at desember beholder gammel sats og at en manuell satsendringsrevurdering starter i januar. Ikke merge til `main` eller deploy før det er gitt klarsignal. Satsen velges etter stønadsmåneden, så det trengs ingen midnattsdeploy.
5. Når de nye satsene er i prod, må saksbehandlerne revurdere berørte, iverksatte vedtak manuelt med årsak «satsendring». Deploy endrer ikke disse vedtakene. Avtal fristen for å iverksette revurderingene med Mirja, slik at de rekker januarutbetalingen.

Bruk uttrekkene, ikke satsendringsjobben, som grunnlag for oppfølgingen. Jobben logger kandidater og endrer ingen vedtak. Når de nye satsene ligger i den ordinære tabellen, kan jobben rapportere berørte saker som avvik i grunnberegningen i stedet for som satsendringskandidater.

## Finn mulige fagsaker som er berørt av nye maks-satser
SQL: 
```sql
SELECT  gib.fagsak_id, v.*, gib.id behandling_id, v.behandling_id behandling_id_for_vedtak, v.barnetilsyn
FROM gjeldende_iverksatte_behandlinger gib
JOIN tilkjent_ytelse ty ON ty.behandling_id = gib.id
JOIN andel_tilkjent_ytelse aty ON ty.id = aty.tilkjent_ytelse
JOIN vedtak v ON v.behandling_id = aty.kilde_behandling_id
WHERE aty.stonad_tom >= '<år som satsendres>-01-01' 
AND gib.stonadstype = 'BARNETILSYN' 
AND aty.belop IN (<gammel sats for 1 barn>, <gammel sats for 2 barn>, <gammel sats for 3 eller flere barn>);
```

Gammel sats finnes i `satserForBarnetilsyn` i `BeregningBarnetilsynUtil.kt`.

Det er verdt å merke seg at spørringen finner bare alle andeler med likt beløp som makssatser, og tar ikke hensyn til antall barn. 
Derfor må det dobbeltsjekkes av både utviklere og funksjonelle at de faktisk skal satsendres.

## Gjennomføringsrutine
- Foreslåtte satser kan legges i `ikkeGjeldendeSatserForBarnetilsyn` til testing. Ikke deploy dem til prod. Bekreft beløpene mot det endelige vedtaket før du oppdaterer `satserForBarnetilsyn`. Avslutt den forrige perioden dagen før de nye satsene gjelder.
- Ta ut rapport med de som må satsjusteres. Det er brukere som treffer maks-sats på barnetilsyn i perioden med ny sats.
- Sjekk om vi har behandlinger som er i pipeline (ikke ennå besluttet) - dersom det er noen av disse som burde beregnes på nytt, må man følge opp disse sakene. Se SQL under.
- Deploy versjon med nye satser til dev for testing sammen med funksjonelle.
- Dersom testingen gikk bra kan nye satser deployes til prod slik at alle behandlinger som gjøres fra nå, blir riktig i perioder med nye satser.

Det kan potensielt bli feil dersom det lagres andre beløp på vedtak enn det saksbehandler har sett ved beregning. Feil i brev?

Gjennomfør manuell revurdering type satsendring før utbetaling i januar, sammen med saksbehandlere.

```sql
SELECT b.id, v.barnetilsyn, aty.* FROM fagsak f
JOIN behandling b ON f.id=b.fagsak_id
JOIN tilkjent_ytelse ty ON b.id = ty.behandling_id
JOIN andel_tilkjent_ytelse aty ON aty.tilkjent_ytelse=ty.id
JOIN vedtak v ON v.behandling_id = b.id
WHERE stonadstype='BARNETILSYN' AND status != 'FERDIGSTILT';
```

Ta med andeler der `stonad_tom` er på eller etter virkningsdatoen. Sammenlign lagret beløp med ny beregning for samme stønadsmåned. Ved en økning kan en behandling være berørt selv om det lagrede beløpet er lavere enn den nye makssatsen.

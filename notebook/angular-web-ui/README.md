# Notebook web UI

Web UI for the DDM-PS-Eval coordinator. The steps create an instance, partition and scatter data, send an algorithm
and run it. All runs are listed with their quality, time and size of the models sent. *Experiments* runs one algorithm many times
on many partitionings and compares them.

## Run

Needs Node 26 (see `.nvmrc`; Angular 22 also accepts 22.22.3 or newer and 24.15 or newer).

```
nvm use
npm install
npm start
```

The app opens on http://localhost:4200 and expects the coordinator on http://localhost:7000. Set another address in
`public/config.json`.

```
npm test          # unit tests (Vitest)
npm run build     # production build in dist/
```

## Good to know

- The label spread shows how many samples of each label every node got. With more than 8 labels it is shown as a table. It is
  not calculated for more than 100 labels.
- A run keeps the partitioning it used, so scattering the data again does not change earlier runs.
- Metrics of a single run are calculated when it finishes while the UI is open, or when it is selected. In experiments the
  coordinator calculates them.
  AMI is calculated only on request, because it can take minutes on large datasets.
- Single runs are listed until the coordinator is restarted. Experiments are saved and stay.
- Algorithms and strategies describe their own parameters, starting values and limits in `availableParameters()`.
  The partitionings filled in for a new experiment are in `src/app/logic/partitionings.ts`.

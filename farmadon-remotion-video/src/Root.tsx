import React from "react";
import { Composition } from "remotion";
import { FarmadonPromo } from "./FarmadonPromo";
import { FarmadonSquare } from "./FarmadonSquare";

export const RemotionRoot: React.FC = () => {
  return (
    <>
    <Composition
      id="FarmadonPromo"
      component={FarmadonPromo}
      durationInFrames={390}
      fps={30}
      width={1920}
      height={1080}
    />
    <Composition
      id="FarmadonSquare"
      component={FarmadonSquare}
      durationInFrames={660}
      fps={30}
      width={1920}
      height={1080}
    />
    </>
  );
};

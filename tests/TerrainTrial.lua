Events.OnGameBoot.Add(function()
    debugScenarios.TerrainTrial = {
        name="Terrain crossing trial",forceLaunch=true,startLoc={x=10835,y=10144,z=0},
        setSandbox=function() SandboxVars.Zombies=6; SandboxVars.ZombieLore.ZombiesFenceLunge=false end,
        onStart=function()
            local player=getPlayer()
            player:setInvisible(true)
            player:setGodMod(true)
            local function tick()
                local result=TerrainTrial.tick(player)
                if result==1 then
                    print("WILDPROBE PASS")
                    Events.OnTick.Remove(tick)
                elseif result==-1 then
                    print("TERRAINFAIL")
                    Events.OnTick.Remove(tick)
                end
            end
            Events.OnTick.Add(tick)
        end
    }
    getDebugOptions():setBoolean("DebugScenario.ForceLaunch",true)
end)
